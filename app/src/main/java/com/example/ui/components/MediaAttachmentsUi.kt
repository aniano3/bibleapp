package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.example.data.AttachmentMediaKind
import com.example.data.AttachmentStorageManager
import com.example.data.DomainType
import com.example.data.EntryAttachment
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ensures only one inline AudioPlayer or VideoPlayer plays at a time.
 */
object MediaPlaybackCoordinator {
    private var activeId: String? = null
    private var activePauseCallback: (() -> Unit)? = null

    fun acquire(id: String, onPauseSelf: () -> Unit) {
        if (activeId != id) {
            runCatching { activePauseCallback?.invoke() }
            activeId = id
            activePauseCallback = onPauseSelf
        }
    }

    fun release(id: String) {
        if (activeId == id) {
            activeId = null
            activePauseCallback = null
        }
    }
}

@Composable
fun rememberAttachmentStorage(): AttachmentStorageManager {
    val context = LocalContext.current
    return remember(context.applicationContext) { AttachmentStorageManager(context.applicationContext) }
}

@Stable
class AttachmentViewerState {
    var previewImage by mutableStateOf<EntryAttachment?>(null)
    var previewVideo by mutableStateOf<EntryAttachment?>(null)
    var previewPdf by mutableStateOf<EntryAttachment?>(null)
    var renameTarget by mutableStateOf<EntryAttachment?>(null)
    var deleteTarget by mutableStateOf<EntryAttachment?>(null)
}

@Composable
fun rememberAttachmentViewerState(): AttachmentViewerState = remember { AttachmentViewerState() }

fun mediaKindIcon(kind: AttachmentMediaKind): ImageVector = when (kind) {
    AttachmentMediaKind.IMAGE -> Icons.Outlined.Image
    AttachmentMediaKind.VIDEO -> Icons.Outlined.VideoFile
    AttachmentMediaKind.AUDIO -> Icons.Outlined.AudioFile
    AttachmentMediaKind.PDF -> Icons.Outlined.PictureAsPdf
    AttachmentMediaKind.DOCUMENT -> Icons.Outlined.Description
    AttachmentMediaKind.OTHER -> Icons.AutoMirrored.Outlined.InsertDriveFile
}

@Composable
fun AttachmentAddBar(
    onPickImagesVideos: () -> Unit,
    onPickAudio: () -> Unit,
    onPickPdf: () -> Unit,
    onPickAnyFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AttachmentAddChip(
            icon = Icons.Outlined.PhotoLibrary,
            label = "Foto / Video",
            tint = palette.accent,
            testTag = "attach_pick_media",
            onClick = onPickImagesVideos
        )
        AttachmentAddChip(
            icon = Icons.Outlined.GraphicEq,
            label = "Audio",
            tint = palette.accent,
            testTag = "attach_pick_audio",
            onClick = onPickAudio
        )
        AttachmentAddChip(
            icon = Icons.Outlined.PictureAsPdf,
            label = "PDF",
            tint = palette.accent,
            testTag = "attach_pick_pdf",
            onClick = onPickPdf
        )
        AttachmentAddChip(
            icon = Icons.Outlined.AttachFile,
            label = "Alle Dateien",
            tint = palette.text,
            testTag = "attach_pick_any",
            onClick = onPickAnyFiles
        )
    }
}

@Composable
private fun AttachmentAddChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    SanctuaryGlassPill(
        horizontalPadding = 12.dp,
        verticalPadding = 8.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = palette.text,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1
        )
    }
}

/**
 * Shared dialogs host for Image Lightbox, Video ExoPlayer Modal, Offline PDF Renderer,
 * Rename Dialog, and Delete Confirmation Dialog.
 */
@Composable
fun AttachmentViewerHost(
    state: AttachmentViewerState,
    storage: AttachmentStorageManager,
    onExportAttachment: (EntryAttachment) -> Unit,
    onRenameAttachment: (EntryAttachment, String) -> Unit,
    onDeleteAttachment: (EntryAttachment) -> Unit,
    entryInfoFor: ((EntryAttachment) -> Pair<String, DomainType?>?)? = null,
    onOpenEntry: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current

    fun shareAttachment(att: EntryAttachment) {
        runCatching {
            val intent = storage.buildShareIntent(att)
            context.startActivity(Intent.createChooser(intent, att.fileName))
        }.onFailure {
            Toast.makeText(context, "Datei konnte nicht geteilt werden", Toast.LENGTH_SHORT).show()
        }
    }

    fun openExternal(att: EntryAttachment) {
        runCatching {
            val intent = storage.buildViewIntent(att)
            context.startActivity(Intent.createChooser(intent, "Öffnen mit…"))
        }.onFailure {
            Toast.makeText(context, "Keine passende App gefunden", Toast.LENGTH_SHORT).show()
        }
    }

    state.previewImage?.let { imgAtt ->
        val info = entryInfoFor?.invoke(imgAtt)
        ImageViewerDialog(
            attachment = imgAtt,
            storage = storage,
            entryTitle = info?.first,
            onOpenEntry = if (info != null && onOpenEntry != null) {
                {
                    state.previewImage = null
                    onOpenEntry(imgAtt.entryId)
                }
            } else null,
            onDismiss = { state.previewImage = null },
            onShare = { shareAttachment(imgAtt) },
            onExport = { onExportAttachment(imgAtt) }
        )
    }

    state.previewVideo?.let { vidAtt ->
        val info = entryInfoFor?.invoke(vidAtt)
        VideoPlayerDialog(
            attachment = vidAtt,
            storage = storage,
            entryTitle = info?.first,
            onOpenEntry = if (info != null && onOpenEntry != null) {
                {
                    state.previewVideo = null
                    onOpenEntry(vidAtt.entryId)
                }
            } else null,
            onDismiss = { state.previewVideo = null },
            onShare = { shareAttachment(vidAtt) },
            onExport = { onExportAttachment(vidAtt) }
        )
    }

    state.previewPdf?.let { pdfAtt ->
        val info = entryInfoFor?.invoke(pdfAtt)
        PdfViewerDialog(
            attachment = pdfAtt,
            storage = storage,
            entryTitle = info?.first,
            onOpenEntry = if (info != null && onOpenEntry != null) {
                {
                    state.previewPdf = null
                    onOpenEntry(pdfAtt.entryId)
                }
            } else null,
            onDismiss = { state.previewPdf = null },
            onShare = { shareAttachment(pdfAtt) },
            onExport = { onExportAttachment(pdfAtt) },
            onOpenExternal = { openExternal(pdfAtt) }
        )
    }

    state.renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.fileName) }
        AlertDialog(
            onDismissRequest = { state.renameTarget = null },
            shape = RoundedCornerShape(14.dp),
            containerColor = palette.surface,
            tonalElevation = 0.dp,
            title = { Text("Anhang umbenennen", color = palette.text) },
            text = {
                SanctuaryTonalTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Dateiname") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (text.isNotBlank()) {
                            onRenameAttachment(target, text.trim())
                        }
                        state.renameTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.ctaBg,
                        contentColor = palette.ctaText
                    ),
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                ) {
                    Text("Speichern", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { state.renameTarget = null }) {
                    Text("Abbrechen", color = palette.muted)
                }
            }
        )
    }

    state.deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { state.deleteTarget = null },
            shape = RoundedCornerShape(14.dp),
            containerColor = palette.surface,
            tonalElevation = 0.dp,
            title = { Text("Anhang löschen?", color = palette.text) },
            text = {
                Text(
                    "„${target.fileName}“ (${AttachmentStorageManager.formatFileSize(target.sizeBytes)}) wird dauerhaft vom Gerät entfernt.",
                    color = palette.muted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAttachment(target)
                        state.deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.dangerBg,
                        contentColor = palette.danger
                    ),
                    shape = RoundedCornerShape(10.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp)
                ) {
                    Text("Löschen", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { state.deleteTarget = null }) {
                    Text("Abbrechen", color = palette.muted)
                }
            }
        )
    }
}

@Composable
fun AttachmentSourceEntryPill(
    entryTitle: String?,
    entryDomain: DomainType? = null,
    onOpenEntry: (() -> Unit)?,
    showMissingFallback: Boolean = false,
    compact: Boolean = false,
    testTag: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val hasValidSource = !entryTitle.isNullOrBlank() && onOpenEntry != null
    if (!hasValidSource && !showMissingFallback) return

    val pillShape = RoundedCornerShape(7.dp)
    val dotColor = entryDomain?.let { palette.domainColors(it).bar } ?: palette.accent
    val displayLabel = when {
        hasValidSource && compact -> entryTitle!!
        hasValidSource && entryDomain != null -> "${entryDomain.label} · ${entryTitle!!}"
        hasValidSource -> "Eintrag: ${entryTitle!!}"
        else -> "Quelle: Eintrag nicht gefunden"
    }

    Row(
        modifier = modifier
            .then(if (hasValidSource) Modifier.minimumInteractiveComponentSize() else Modifier)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(pillShape)
            .background(palette.surfaceFloating)
            .border(1.dp, palette.border, pillShape)
            .then(if (hasValidSource) Modifier.clickable(onClick = onOpenEntry!!) else Modifier)
            .padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 4.dp else 5.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (hasValidSource) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Text(
            text = displayLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (hasValidSource) palette.text else palette.muted,
                fontWeight = if (hasValidSource) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = if (compact) 10.5.sp else 11.5.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (hasValidSource) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Zum Eintrag springen",
                tint = palette.accent,
                modifier = Modifier.size(if (compact) 11.dp else 12.dp)
            )
        }
    }
}

@Composable
fun AttachmentCardItem(
    attachment: EntryAttachment,
    storage: AttachmentStorageManager,
    viewerState: AttachmentViewerState,
    onExportAttachment: (EntryAttachment) -> Unit,
    entryTitle: String? = null,
    entryDomain: DomainType? = null,
    showSourceBadge: Boolean = false,
    onOpenEntry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    val file = remember(attachment.relativePath) { storage.resolveFile(attachment) }
    val exists = remember(attachment.id, attachment.relativePath) { file.exists() && file.isFile }
    val dateLabel = remember(attachment.createdAt) {
        if (attachment.createdAt > 0L) {
            SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(Date(attachment.createdAt))
        } else ""
    }

    fun openDefault() {
        if (!exists) {
            Toast.makeText(context, "Lokale Datei nicht gefunden", Toast.LENGTH_SHORT).show()
            return
        }
        when (attachment.mediaKind) {
            AttachmentMediaKind.IMAGE -> viewerState.previewImage = attachment
            AttachmentMediaKind.VIDEO -> viewerState.previewVideo = attachment
            AttachmentMediaKind.PDF -> viewerState.previewPdf = attachment
            else -> {
                runCatching {
                    context.startActivity(Intent.createChooser(storage.buildViewIntent(attachment), "Öffnen mit…"))
                }.onFailure {
                    Toast.makeText(context, "Keine passende App für diesen Dateityp", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (attachment.mediaKind == AttachmentMediaKind.AUDIO) {
        InlineAudioPlayerCard(
            attachment = attachment,
            file = file,
            exists = exists,
            dateLabel = dateLabel,
            entryTitle = entryTitle,
            entryDomain = entryDomain,
            showSourceBadge = showSourceBadge,
            onOpenEntry = onOpenEntry,
            onShare = {
                runCatching {
                    context.startActivity(Intent.createChooser(storage.buildShareIntent(attachment), attachment.fileName))
                }
            },
            onExport = { onExportAttachment(attachment) },
            onRename = { viewerState.renameTarget = attachment },
            onDelete = { viewerState.deleteTarget = attachment },
            modifier = modifier
        )
        return
    }

    var menuExpanded by remember { mutableStateOf(false) }

    val thumbFile: File? by produceState<File?>(
        initialValue = if (attachment.mediaKind == AttachmentMediaKind.IMAGE && exists) file else null,
        key1 = attachment.id,
        key2 = exists
    ) {
        value = when {
            !exists -> null
            attachment.mediaKind == AttachmentMediaKind.IMAGE -> file
            attachment.mediaKind == AttachmentMediaKind.VIDEO -> storage.getOrCreateVideoThumbnail(attachment)
            attachment.mediaKind == AttachmentMediaKind.PDF -> storage.getOrCreatePdfThumbnail(attachment)
            else -> null
        }
    }

    SanctuaryGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("attachment_card_${attachment.id}"),
        cornerRadius = 11.dp,
        onClick = { openDefault() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Thumbnail / Media Type Tile
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.surfaceFloating),
                contentAlignment = Alignment.Center
            ) {
                if (thumbFile != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(thumbFile)
                            .size(Size(320, 320))
                            .crossfade(true)
                            .build(),
                        contentDescription = attachment.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (attachment.mediaKind == AttachmentMediaKind.VIDEO) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xA60E1116)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PlayArrow,
                                contentDescription = "Video abspielen",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else if (attachment.mediaKind == AttachmentMediaKind.PDF) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xCC1E293B))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "PDF",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    val extLabel = attachment.fileName.substringAfterLast('.', "")
                        .uppercase(Locale.ROOT)
                        .take(5)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = mediaKindIcon(attachment.mediaKind),
                            contentDescription = attachment.mediaKind.label,
                            tint = palette.accent,
                            modifier = Modifier.size(24.dp)
                        )
                        if (extLabel.isNotBlank()) {
                            Text(
                                text = extLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    color = palette.muted,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Metadata
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = attachment.fileName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val metaParts = buildList {
                    add(attachment.mediaKind.label)
                    add(AttachmentStorageManager.formatFileSize(attachment.sizeBytes))
                    if (attachment.durationMs > 0L) {
                        add(AttachmentStorageManager.formatDuration(attachment.durationMs))
                    } else if (attachment.width > 0 && attachment.height > 0) {
                        add("${attachment.width}×${attachment.height}")
                    }
                    if (dateLabel.isNotBlank()) add(dateLabel)
                }
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                AttachmentSourceEntryPill(
                    entryTitle = entryTitle,
                    entryDomain = entryDomain,
                    onOpenEntry = onOpenEntry,
                    showMissingFallback = showSourceBadge,
                    testTag = "attachment_source_${attachment.id}",
                    modifier = Modifier.padding(top = 2.dp)
                )
                if (!exists) {
                    Text(
                        text = "Datei fehlt lokal",
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.danger)
                    )
                }
            }

            // Overflow actions
            Box {
                SanctuaryGlassIconButton(
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = "Aktionen für ${attachment.fileName}",
                    onClick = { menuExpanded = true },
                    size = 36.dp,
                    iconSize = 18.dp
                )
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(11.dp),
                    border = BorderStroke(1.dp, palette.border),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    containerColor = palette.surfaceFloating
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                when (attachment.mediaKind) {
                                    AttachmentMediaKind.VIDEO -> "Abspielen"
                                    AttachmentMediaKind.IMAGE -> "Anzeigen"
                                    AttachmentMediaKind.PDF -> "PDF lesen"
                                    else -> "Öffnen"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            openDefault()
                        }
                    )
                    if (attachment.mediaKind == AttachmentMediaKind.PDF) {
                        DropdownMenuItem(
                            text = { Text("Extern öffnen") },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(storage.buildViewIntent(attachment), "Öffnen mit…")
                                    )
                                }
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Teilen") },
                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(storage.buildShareIntent(attachment), attachment.fileName)
                                )
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Speichern unter…") },
                        leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onExportAttachment(attachment)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Umbenennen") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            viewerState.renameTarget = attachment
                        }
                    )
                    if (onOpenEntry != null) {
                        DropdownMenuItem(
                            text = { Text("Zum Eintrag") },
                            leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onOpenEntry()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Löschen", color = palette.danger) },
                        leadingIcon = {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = palette.danger)
                        },
                        onClick = {
                            menuExpanded = false
                            viewerState.deleteTarget = attachment
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AttachmentGridTile(
    attachment: EntryAttachment,
    storage: AttachmentStorageManager,
    viewerState: AttachmentViewerState,
    entryTitle: String? = null,
    entryDomain: DomainType? = null,
    showSourceBadge: Boolean = false,
    onOpenEntry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalSanctuaryColors.current
    val file = remember(attachment.relativePath) { storage.resolveFile(attachment) }
    val exists = remember(attachment.id, attachment.relativePath) { file.exists() && file.isFile }
    val isAudio = attachment.mediaKind == AttachmentMediaKind.AUDIO
    var audioPlaying by remember(attachment.id) { mutableStateOf(false) }

    val gridAudioPlayer = remember(attachment.id, file.absolutePath, exists, isAudio) {
        if (!exists || !isAudio) null
        else {
            ExoPlayer.Builder(context.applicationContext).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                prepare()
            }
        }
    }

    DisposableEffect(gridAudioPlayer, attachment.id) {
        if (gridAudioPlayer == null) {
            return@DisposableEffect onDispose {}
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                audioPlaying = playing
                if (playing) {
                    MediaPlaybackCoordinator.acquire("grid_${attachment.id}") {
                        gridAudioPlayer.pause()
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    gridAudioPlayer.seekTo(0L)
                    gridAudioPlayer.pause()
                }
            }
        }
        gridAudioPlayer.addListener(listener)
        onDispose {
            MediaPlaybackCoordinator.release("grid_${attachment.id}")
            gridAudioPlayer.removeListener(listener)
            gridAudioPlayer.release()
        }
    }

    val thumbFile: File? by produceState<File?>(
        initialValue = if (attachment.mediaKind == AttachmentMediaKind.IMAGE && exists) file else null,
        key1 = attachment.id,
        key2 = exists
    ) {
        value = when {
            !exists -> null
            attachment.mediaKind == AttachmentMediaKind.IMAGE -> file
            attachment.mediaKind == AttachmentMediaKind.VIDEO -> storage.getOrCreateVideoThumbnail(attachment)
            attachment.mediaKind == AttachmentMediaKind.PDF -> storage.getOrCreatePdfThumbnail(attachment)
            else -> null
        }
    }

    SanctuaryGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("attachment_grid_${attachment.id}"),
        cornerRadius = 11.dp,
        onClick = {
            if (!exists) return@SanctuaryGlassCard
            when (attachment.mediaKind) {
                AttachmentMediaKind.IMAGE -> viewerState.previewImage = attachment
                AttachmentMediaKind.VIDEO -> viewerState.previewVideo = attachment
                AttachmentMediaKind.PDF -> viewerState.previewPdf = attachment
                AttachmentMediaKind.AUDIO -> {
                    val p = gridAudioPlayer ?: return@SanctuaryGlassCard
                    if (p.isPlaying) {
                        p.pause()
                    } else {
                        MediaPlaybackCoordinator.acquire("grid_${attachment.id}") { p.pause() }
                        p.play()
                    }
                }
                else -> runCatching {
                    context.startActivity(Intent.createChooser(storage.buildViewIntent(attachment), "Öffnen mit…"))
                }
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .background(palette.surfaceFloating),
                contentAlignment = Alignment.Center
            ) {
                if (thumbFile != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(thumbFile)
                            .size(Size(480, 480))
                            .crossfade(true)
                            .build(),
                        contentDescription = attachment.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (isAudio) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (audioPlaying) palette.ctaBg else palette.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (audioPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (audioPlaying) "Pause" else "Audio abspielen",
                            tint = if (audioPlaying) Color.White else palette.accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = mediaKindIcon(attachment.mediaKind),
                        contentDescription = attachment.mediaKind.label,
                        tint = palette.accent,
                        modifier = Modifier.size(34.dp)
                    )
                }
                if (attachment.mediaKind == AttachmentMediaKind.VIDEO) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xA60E1116)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayArrow,
                            contentDescription = "Abspielen",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xB30E1116))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (attachment.durationMs > 0L) {
                            AttachmentStorageManager.formatDuration(attachment.durationMs)
                        } else {
                            attachment.mediaKind.label
                        },
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = attachment.fileName,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = palette.text,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = AttachmentStorageManager.formatFileSize(attachment.sizeBytes),
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                    maxLines = 1
                )
                AttachmentSourceEntryPill(
                    entryTitle = entryTitle,
                    entryDomain = entryDomain,
                    onOpenEntry = onOpenEntry,
                    showMissingFallback = showSourceBadge,
                    compact = true,
                    testTag = "attachment_grid_source_${attachment.id}",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun InlineAudioPlayerCard(
    attachment: EntryAttachment,
    file: File,
    exists: Boolean,
    dateLabel: String,
    entryTitle: String?,
    entryDomain: DomainType? = null,
    showSourceBadge: Boolean = false,
    onOpenEntry: (() -> Unit)?,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalSanctuaryColors.current
    val display = LocalDisplaySettings.current
    var isPlaying by remember(attachment.id) { mutableStateOf(false) }
    var positionMs by remember(attachment.id) { mutableLongStateOf(0L) }
    var durationMs by remember(attachment.id) { mutableLongStateOf(attachment.durationMs.coerceAtLeast(0L)) }
    var speedIndex by remember(attachment.id) { mutableIntStateOf(0) }
    val speeds = remember { listOf(1.0f, 1.25f, 1.5f, 2.0f) }
    var playerError by remember(attachment.id) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    val exoPlayer = remember(attachment.id, file.absolutePath, exists) {
        if (!exists) null
        else {
            ExoPlayer.Builder(context.applicationContext).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                prepare()
            }
        }
    }

    DisposableEffect(exoPlayer, attachment.id) {
        if (exoPlayer == null) {
            return@DisposableEffect onDispose { MediaPlaybackCoordinator.release(attachment.id) }
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    MediaPlaybackCoordinator.acquire(attachment.id) {
                        exoPlayer.pause()
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = exoPlayer.duration
                if (dur > 0L && dur != androidx.media3.common.C.TIME_UNSET) {
                    durationMs = dur
                }
                if (playbackState == Player.STATE_ENDED) {
                    exoPlayer.seekTo(0L)
                    exoPlayer.pause()
                    positionMs = 0L
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                playerError = true
                isPlaying = false
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            MediaPlaybackCoordinator.release(attachment.id)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isPlaying, exoPlayer) {
        while (isPlaying && exoPlayer != null) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0L && dur != androidx.media3.common.C.TIME_UNSET) {
                durationMs = dur
            }
            delay(200L)
        }
    }

    SanctuaryGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("audio_player_card_${attachment.id}"),
        cornerRadius = 11.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SanctuaryGlassIconButton(
                    icon = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Abspielen",
                    active = isPlaying,
                    size = SanctuaryControlTokens.ControlHeight,
                    iconSize = SanctuaryControlTokens.StandaloneIconSize,
                    modifier = Modifier.testTag("audio_toggle_${attachment.id}"),
                    onClick = {
                        val player = exoPlayer ?: return@SanctuaryGlassIconButton
                        if (player.isPlaying) {
                            player.pause()
                        } else {
                            MediaPlaybackCoordinator.acquire(attachment.id) {
                                player.pause()
                            }
                            player.play()
                        }
                    }
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = attachment.fileName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val info = buildList {
                        add("Audio")
                        add(AttachmentStorageManager.formatFileSize(attachment.sizeBytes))
                        if (dateLabel.isNotBlank()) add(dateLabel)
                    }.joinToString(" · ")
                    Text(
                        text = if (playerError || !exists) "Wiedergabe nicht verfügbar" else info,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (playerError || !exists) palette.danger else palette.muted
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Speed cycle pill
                val currentSpeed = speeds[speedIndex]
                SanctuaryGlassPill(
                    horizontalPadding = 10.dp,
                    verticalPadding = 6.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            speedIndex = (speedIndex + 1) % speeds.size
                            exoPlayer?.setPlaybackSpeed(speeds[speedIndex])
                        }
                ) {
                    Text(
                        text = "${if (currentSpeed == 1.0f || currentSpeed == 2.0f) currentSpeed.toInt().toString() else currentSpeed}×",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (currentSpeed > 1.0f) palette.accent else palette.text,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Box {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.MoreVert,
                        contentDescription = "Audio-Aktionen",
                        onClick = { menuExpanded = true },
                        size = 36.dp,
                        iconSize = 18.dp
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, palette.border),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        containerColor = palette.surfaceFloating
                    ) {
                        DropdownMenuItem(
                            text = { Text("Teilen") },
                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                            onClick = { menuExpanded = false; onShare() }
                        )
                        DropdownMenuItem(
                            text = { Text("Speichern unter…") },
                            leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                            onClick = { menuExpanded = false; onExport() }
                        )
                        DropdownMenuItem(
                            text = { Text("Umbenennen") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = { menuExpanded = false; onRename() }
                        )
                        if (onOpenEntry != null) {
                            DropdownMenuItem(
                                text = { Text("Zum Eintrag") },
                                leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                                onClick = { menuExpanded = false; onOpenEntry() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Löschen", color = palette.danger) },
                            leadingIcon = {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = palette.danger)
                            },
                            onClick = { menuExpanded = false; onDelete() }
                        )
                    }
                }
            }

            if (exists && !playerError) {
                val safeDuration = durationMs.coerceAtLeast(1L)
                val fraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                Slider(
                    value = fraction,
                    onValueChange = { target ->
                        val seekTarget = (target * safeDuration).toLong()
                        positionMs = seekTarget
                        exoPlayer?.seekTo(seekTarget)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.surfaceFloating
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AttachmentStorageManager.formatDuration(positionMs),
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                    )
                    Text(
                        text = if (durationMs > 0L) AttachmentStorageManager.formatDuration(durationMs) else "--:--",
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted)
                    )
                }
            }

            AttachmentSourceEntryPill(
                entryTitle = entryTitle,
                entryDomain = entryDomain,
                onOpenEntry = onOpenEntry,
                showMissingFallback = showSourceBadge,
                testTag = "attachment_audio_source_${attachment.id}"
            )
        }
    }
}

@Composable
fun ImageViewerDialog(
    attachment: EntryAttachment,
    storage: AttachmentStorageManager,
    entryTitle: String? = null,
    onOpenEntry: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit
) {
    val context = LocalContext.current
    val file = remember(attachment.relativePath) { storage.resolveFile(attachment) }
    var scale by remember(attachment.id) { mutableFloatStateOf(1f) }
    var offset by remember(attachment.id) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF00B0E14))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(attachment.id) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = nextScale
                            offset = if (nextScale > 1.02f) {
                                Offset(offset.x + pan.x, offset.y + pan.y)
                            } else {
                                Offset.Zero
                            }
                        }
                    }
                    .pointerInput(attachment.id) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.1f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.4f
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(file)
                        .crossfade(true)
                        .build(),
                    contentDescription = attachment.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }

            // Top Frosted Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xD9191816))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachment.fileName,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = buildList {
                        add(AttachmentStorageManager.formatFileSize(attachment.sizeBytes))
                        if (attachment.width > 0 && attachment.height > 0) {
                            add("${attachment.width}×${attachment.height}")
                        }
                        if (!entryTitle.isNullOrBlank()) {
                            add(entryTitle)
                        }
                    }.joinToString(" · ")
                    Text(
                        text = sub,
                        color = Color(0xB8FFFFFF),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onOpenEntry != null) {
                    ViewerTopIconButton(Icons.Outlined.Description, "Zum Eintrag", onOpenEntry)
                }
                ViewerTopIconButton(Icons.Outlined.Download, "Speichern unter", onExport)
                ViewerTopIconButton(Icons.Outlined.Share, "Teilen", onShare)
                ViewerTopIconButton(Icons.Outlined.Close, "Schließen", onDismiss)
            }
        }
    }
}

@Composable
fun VideoPlayerDialog(
    attachment: EntryAttachment,
    storage: AttachmentStorageManager,
    entryTitle: String? = null,
    onOpenEntry: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit
) {
    val context = LocalContext.current
    val file = remember(attachment.relativePath) { storage.resolveFile(attachment) }
    val exoPlayer = remember(attachment.id, file.absolutePath) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer, attachment.id) {
        MediaPlaybackCoordinator.acquire("video_${attachment.id}") {
            exoPlayer.pause()
        }
        onDispose {
            MediaPlaybackCoordinator.release("video_${attachment.id}")
            exoPlayer.release()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF8090B10))
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        keepScreenOn = true
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xD9191816))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Videocam,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachment.fileName,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val videoSub = buildList {
                        add(AttachmentStorageManager.formatFileSize(attachment.sizeBytes))
                        if (!entryTitle.isNullOrBlank()) add(entryTitle)
                    }.joinToString(" · ")
                    Text(
                        text = videoSub,
                        color = Color(0xB8FFFFFF),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onOpenEntry != null) {
                    ViewerTopIconButton(Icons.Outlined.Description, "Zum Eintrag", onOpenEntry)
                }
                ViewerTopIconButton(Icons.Outlined.Download, "Speichern unter", onExport)
                ViewerTopIconButton(Icons.Outlined.Share, "Teilen", onShare)
                ViewerTopIconButton(Icons.Outlined.Close, "Schließen", onDismiss)
            }
        }
    }
}

@Composable
fun PdfViewerDialog(
    attachment: EntryAttachment,
    storage: AttachmentStorageManager,
    entryTitle: String? = null,
    onOpenEntry: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onOpenExternal: () -> Unit
) {
    var pageCount by remember(attachment.id) { mutableIntStateOf(0) }
    var currentPage by remember(attachment.id) { mutableIntStateOf(0) }
    var pageBitmap by remember(attachment.id) { mutableStateOf<ImageBitmap?>(null) }
    var isRendering by remember(attachment.id) { mutableStateOf(true) }
    var scale by remember(attachment.id) { mutableFloatStateOf(1f) }
    var offset by remember(attachment.id) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(attachment.id) {
        pageCount = storage.getPdfPageCount(attachment)
    }

    LaunchedEffect(attachment.id, currentPage, pageCount) {
        if (pageCount <= 0) {
            isRendering = false
            return@LaunchedEffect
        }
        isRendering = true
        scale = 1f
        offset = Offset.Zero
        val bmp: Bitmap? = storage.renderPdfPage(attachment, currentPage, targetWidthPx = 1500)
        pageBitmap = bmp?.asImageBitmap()
        isRendering = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF410141C))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xD9191816))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.PictureAsPdf,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = attachment.fileName,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val pdfSub = buildList {
                        add(AttachmentStorageManager.formatFileSize(attachment.sizeBytes))
                        if (!entryTitle.isNullOrBlank()) add(entryTitle)
                    }.joinToString(" · ")
                    Text(
                        text = pdfSub,
                        color = Color(0xB8FFFFFF),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onOpenEntry != null) {
                    ViewerTopIconButton(Icons.Outlined.Description, "Zum Eintrag", onOpenEntry)
                }
                ViewerTopIconButton(Icons.AutoMirrored.Outlined.OpenInNew, "Extern öffnen", onOpenExternal)
                ViewerTopIconButton(Icons.Outlined.Download, "Speichern unter", onExport)
                ViewerTopIconButton(Icons.Outlined.Share, "Teilen", onShare)
                ViewerTopIconButton(Icons.Outlined.Close, "Schließen", onDismiss)
            }

            // PDF Page viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .pointerInput(attachment.id, currentPage) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            offset = if (nextScale > 1.02f) {
                                Offset(offset.x + pan.x, offset.y + pan.y)
                            } else {
                                Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val img = pageBitmap
                when {
                    img != null -> {
                        Image(
                            bitmap = img,
                            contentDescription = "PDF Seite ${currentPage + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                        )
                    }
                    isRendering -> {
                        CircularProgressIndicator(color = Color.White)
                    }
                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "PDF konnte intern nicht gerendert werden.",
                                color = Color.White
                            )
                            TextButton(onClick = onOpenExternal) {
                                Text("Mit externer App öffnen", color = Color(0xFF93C5FD))
                            }
                        }
                    }
                }
            }

            // Page switcher bar
            if (pageCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xD9191816))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ViewerTopIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Vorherige Seite",
                            enabled = currentPage > 0,
                            onClick = { if (currentPage > 0) currentPage-- }
                        )
                        Text(
                            text = "Seite ${currentPage + 1} / $pageCount",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                        ViewerTopIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Nächste Seite",
                            enabled = currentPage < pageCount - 1,
                            onClick = { if (currentPage < pageCount - 1) currentPage++ }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerTopIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(9.dp),
        color = Color(0x26FFFFFF),
        shadowElevation = 0.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) Color.White else Color(0x55FFFFFF),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * Shared empty-state card used in Editor / Reader "Anhänge" tab.
 */
@Composable
fun AttachmentsEmptyStateCard(
    modifier: Modifier = Modifier
) {
    val palette = LocalSanctuaryColors.current
    SanctuaryGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 11.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AttachFile,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "Keine Anhänge",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}
