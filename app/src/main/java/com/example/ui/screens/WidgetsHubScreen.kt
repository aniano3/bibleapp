package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.DisplaySettings
import com.example.data.SqliteBibleModule
import com.example.ui.components.SanctuaryGlassCard
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.theme.LocalSanctuaryColors
import com.example.widget.PlacedWidgetInstance
import com.example.widget.SanctuaryWidgetConfig
import com.example.widget.SanctuaryWidgetKind
import com.example.widget.SanctuaryWidgetPrefsStore
import com.example.widget.SanctuaryWidgetUpdater
import com.example.widget.WidgetConfigActivity
import com.example.widget.WidgetConfigEditorControls
import com.example.widget.WidgetLivePreviewCard
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private fun iconForWidgetKind(kind: SanctuaryWidgetKind): ImageVector = when (kind) {
    SanctuaryWidgetKind.VERSE -> Icons.Outlined.MenuBook
    SanctuaryWidgetKind.QUICK_CAPTURE -> Icons.Outlined.FlashOn
    SanctuaryWidgetKind.LIBRARY -> Icons.Outlined.Bookmarks
}

@Composable
fun WidgetsHubScreen(
    display: DisplaySettings,
    bibleModules: List<SqliteBibleModule> = emptyList(),
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val palette = LocalSanctuaryColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { SanctuaryWidgetPrefsStore(context) }

    var selectedKindId by rememberSaveable { mutableStateOf(SanctuaryWidgetKind.VERSE.id) }
    val selectedKind = remember(selectedKindId) { SanctuaryWidgetKind.fromId(selectedKindId) }
    var templateConfig by remember(selectedKind) {
        mutableStateOf(SanctuaryWidgetConfig.defaultFor(selectedKind))
    }
    var placedInstances by remember { mutableStateOf<List<PlacedWidgetInstance>>(emptyList()) }
    var refreshNonce by remember { mutableStateOf(0) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshNonce++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(selectedKind, refreshNonce) {
        templateConfig = store.loadDefaultTemplate(selectedKind)
        placedInstances = SanctuaryWidgetUpdater.listPlacedWidgets(context)
    }

    val matchingPlaced = remember(placedInstances, selectedKind) {
        placedInstances.filter { it.kind == selectedKind }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SanctuaryPageHeader(
                title = "Homescreen-Widgets",
                subtitle = "${placedInstances.size} aktiv · Vorschau, Deckkraft & Schriftgröße"
            )

            SanctuaryUnifiedActionBar(
                onBack = onBack,
                backTestTag = "widgets_hub_back",
                scrollableCenter = true
            ) {
                // Group 1: Widget Kind Tabs
                SanctuaryGlassPill(
                    containerColor = palette.surfaceFloating,
                    modifier = Modifier.testTag("widgets_hub_tabs")
                ) {
                    SanctuaryWidgetKind.entries.forEach { kind ->
                        val count = placedInstances.count { it.kind == kind }
                        SanctuaryPillTabItem(
                            label = kind.title.substringBefore(" &"),
                            icon = iconForWidgetKind(kind),
                            iconOnly = true,
                            count = if (count > 0) count else null,
                            selected = kind == selectedKind,
                            onClick = { selectedKindId = kind.id },
                            modifier = Modifier.testTag("widget_tab_${kind.id}")
                        )
                    }
                }

                // Group 2: Refresh All Action
                SanctuaryGlassPill(containerColor = palette.surface) {
                    SanctuaryGlassIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "Alle Widgets aktualisieren",
                        onClick = {
                            scope.launch {
                                SanctuaryWidgetUpdater.updateAllNow(context)
                                placedInstances = SanctuaryWidgetUpdater.listPlacedWidgets(context)
                                onShowMessage("Alle Homescreen-Widgets aktualisiert")
                            }
                        },
                        size = 34.dp,
                        iconSize = 17.dp,
                        standalone = false,
                        modifier = Modifier.testTag("widgets_hub_refresh_all")
                    )
                }
            }

            // Widget Info + Pin / Save Template Actions
            SanctuaryGlassCard {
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
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = selectedKind.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = selectedKind.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.muted)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = palette.surfaceFloating
                        ) {
                            Text(
                                text = selectedKind.defaultSizeHint,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = palette.muted,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    store.saveDefaultTemplate(selectedKind, templateConfig)
                                    val sent = SanctuaryWidgetUpdater.requestPinWidget(context, selectedKind)
                                    if (sent) {
                                        onShowMessage("Systemdialog zum Anpinnen geöffnet")
                                    } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                                        onShowMessage("Vorlage gespeichert — Widget über Launcher hinzufügen")
                                    } else {
                                        onShowMessage("Launcher blockiert Direkt-Pin — füge „${selectedKind.title}“ über den Homescreen hinzu")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.ctaBg,
                                contentColor = palette.ctaText
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("widget_pin_button")
                        ) {
                            Icon(Icons.Outlined.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Auf Homescreen",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    store.saveDefaultTemplate(selectedKind, templateConfig)
                                    if (matchingPlaced.isNotEmpty()) {
                                        matchingPlaced.forEach { inst ->
                                            val sameSource = templateConfig.verseSource == inst.config.verseSource
                                            val merged = templateConfig.copy(
                                                cachedVerseRefLabel = if (sameSource) inst.config.cachedVerseRefLabel else "",
                                                cachedVerseBook = if (sameSource) inst.config.cachedVerseBook else "",
                                                cachedVerseChapter = if (sameSource) inst.config.cachedVerseChapter else 0,
                                                cachedVerseNumber = if (sameSource) inst.config.cachedVerseNumber else 0,
                                                cachedVerseText = if (sameSource) inst.config.cachedVerseText else "",
                                                cachedVerseDayKey = if (sameSource) inst.config.cachedVerseDayKey else "",
                                                cachedVerseTranslation = if (sameSource) inst.config.cachedVerseTranslation else "",
                                                cachedVerseLengthId = if (sameSource) inst.config.cachedVerseLengthId else "",
                                                cachedShowVerseNumbers = if (sameSource) inst.config.cachedShowVerseNumbers else templateConfig.showVerseNumbers
                                            )
                                            store.saveConfig(inst.appWidgetId, selectedKind, merged)
                                        }
                                        SanctuaryWidgetUpdater.updateAllNow(context)
                                        placedInstances = SanctuaryWidgetUpdater.listPlacedWidgets(context)
                                        onShowMessage("Design auf ${matchingPlaced.size} aktive(s) Widget(s) angewendet")
                                    } else {
                                        onShowMessage("Standard-Vorlage für neue Widgets gespeichert")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.surfaceFloating,
                                contentColor = palette.text
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("widget_apply_template_button")
                        ) {
                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (matchingPlaced.isNotEmpty()) "Anwenden (${matchingPlaced.size})" else "Als Vorlage",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Live Preview over Wallpaper
            WidgetLivePreviewCard(
                config = templateConfig,
                appDisplay = display,
                bibleModules = bibleModules
            )

            // Active placed instances of this widget type
            if (matchingPlaced.isNotEmpty()) {
                SanctuaryGlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DashboardCustomize,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "Platzierte Widgets (${matchingPlaced.size})",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        matchingPlaced.forEach { inst ->
                            val opacityPct = (inst.config.backgroundOpacity * 100f).roundToInt()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.surfaceFloating)
                                    .clickable {
                                        val cfgIntent = Intent(context, WidgetConfigActivity::class.java).apply {
                                            action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                                            data = Uri.parse("sanctuary://widget_config/${inst.kind.id}/${inst.appWidgetId}")
                                            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, inst.appWidgetId)
                                            putExtra(WidgetConfigActivity.EXTRA_WIDGET_KIND, inst.kind.id)
                                        }
                                        context.startActivity(cfgIntent)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Widget #${inst.appWidgetId} · ${inst.config.themeChoice.label}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = palette.text,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Schrift ${inst.config.fontSizeSp}sp · Deckkraft $opacityPct% · ${inst.config.fontStyle.label}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = palette.muted),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = "Anpassen",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Full Customization Controls (Schriftgröße, Deckkraft, Design, Inhalt, Glaskante...)
            WidgetConfigEditorControls(
                config = templateConfig,
                onChange = { templateConfig = it },
                bibleModules = bibleModules
            )
        }
    }
}
