package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FolderSyncConfig
import com.example.sync.FolderSyncPhase
import com.example.sync.FolderSyncState
import com.example.ui.theme.LocalDisplaySettings
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.SanctuaryColorPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceSyncBottomSheet(
    folderConfig: FolderSyncConfig,
    folderState: FolderSyncState,
    onPickSyncFolder: () -> Unit,
    onToggleFolderSyncEnabled: (Boolean) -> Unit,
    onToggleFolderSyncBidirectional: (Boolean) -> Unit,
    onForceFolderSyncNow: () -> Unit,
    onDisconnectFolderSync: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceFloating),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OfflinePin,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Lokaler Speicher & Ordner-Sync",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = palette.text,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("sync_modal_close")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Schließen", tint = palette.muted)
                }
            }

            // Local SAF Folder Sync Card
            SanctuaryCard(modifier = Modifier.testTag("sync_folder_card")) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(folderSyncStatusColor(folderState.phase, palette))
                            )
                            Text(
                                text = "Ordner-Sync (Dateimanager)",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        if (folderConfig.isConfigured) {
                            Switch(
                                checked = folderConfig.enabled,
                                onCheckedChange = onToggleFolderSyncEnabled,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.ctaText,
                                    checkedTrackColor = palette.ctaBg
                                ),
                                modifier = Modifier.testTag("folder_sync_enabled_switch")
                            )
                        }
                    }

                    if (folderConfig.isConfigured) {
                        Text(
                            text = "Ordner: ${folderConfig.folderLabel.ifBlank { "Verbunden" }} · ${folderState.statusLabel}",
                            style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                        )
                    }

                    if (folderConfig.isConfigured && folderState.lastSummary.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.surfaceFloating,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = folderState.lastSummary,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (folderState.phase == FolderSyncPhase.ERROR) palette.danger else palette.text
                                ),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    if (folderConfig.isConfigured) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Automatischer Zwei-Wege-Sync",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = palette.text,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                            Switch(
                                checked = folderConfig.bidirectional,
                                onCheckedChange = onToggleFolderSyncBidirectional,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.ctaText,
                                    checkedTrackColor = palette.ctaBg
                                ),
                                modifier = Modifier.testTag("folder_sync_bidirectional_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onForceFolderSyncNow,
                                enabled = folderState.phase != FolderSyncPhase.SYNCING,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.ctaBg,
                                    contentColor = palette.ctaText
                                ),
                                shape = RoundedCornerShape(10.dp),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("folder_sync_now_button")
                            ) {
                                if (folderState.phase == FolderSyncPhase.SYNCING) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.ctaText
                                    )
                                } else {
                                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Jetzt abgleichen", fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = onPickSyncFolder,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.surfaceFloating,
                                    contentColor = palette.text
                                ),
                                border = BorderStroke(1.dp, palette.border),
                                shape = RoundedCornerShape(10.dp),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("folder_sync_change_button")
                            ) {
                                Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.text)
                                Spacer(Modifier.width(4.dp))
                                Text("Ordner", color = palette.text)
                            }
                        }

                        Button(
                            onClick = onDisconnectFolderSync,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.dangerBg,
                                contentColor = palette.danger
                            ),
                            shape = RoundedCornerShape(10.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("folder_sync_disconnect_button")
                        ) {
                            Icon(Icons.Outlined.FolderOff, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.danger)
                            Spacer(Modifier.width(6.dp))
                            Text("Ordner-Verknüpfung trennen", color = palette.danger, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = onPickSyncFolder,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.ctaBg,
                                contentColor = palette.ctaText
                            ),
                            shape = RoundedCornerShape(10.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("folder_sync_pick_button")
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Lokalen Sync-Ordner wählen", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Local JSON Backup Card
            SanctuaryCard(modifier = Modifier.testTag("sync_backup_card")) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Lokales Backup (JSON)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = palette.text,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Sichere alle Einträge, Sammlungen, Personen, Lesezeichen und Einstellungen als einzelne JSON-Datei oder stelle sie wieder her.",
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onExportJsonBackup,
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
                                .testTag("sync_export_json_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.text)
                            Spacer(Modifier.width(6.dp))
                            Text("Exportieren", color = palette.text, fontWeight = FontWeight.Medium)
                        }
                        Button(
                            onClick = onImportJsonBackup,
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
                                .testTag("sync_import_json_button")
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.text)
                            Spacer(Modifier.width(6.dp))
                            Text("Importieren", color = palette.text, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

fun folderSyncStatusColor(phase: FolderSyncPhase, palette: SanctuaryColorPalette): Color = when (phase) {
    FolderSyncPhase.SYNCED -> Color(0xFF16A34A)
    FolderSyncPhase.SYNCING -> palette.accent
    FolderSyncPhase.ERROR -> palette.danger
    FolderSyncPhase.IDLE -> palette.muted
    FolderSyncPhase.DISABLED -> palette.muted.copy(alpha = 0.55f)
}
