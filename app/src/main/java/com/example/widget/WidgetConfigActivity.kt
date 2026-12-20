package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BibleLibraryManager
import com.example.data.DisplaySettings
import com.example.data.SettingsRepository
import com.example.ui.components.SanctuaryGlassIconButton
import com.example.ui.components.SanctuaryGlassPill
import com.example.ui.components.SanctuaryPageHeader
import com.example.ui.components.SanctuaryPillTabItem
import com.example.ui.components.SanctuaryUnifiedActionBar
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.SanctuaryTheme
import com.example.ui.theme.sanctuaryMeshBackground
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        val cancelResult = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(Activity.RESULT_CANCELED, cancelResult)

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val kind = resolveWidgetKind(appWidgetId)
        val settingsRepo = SettingsRepository(applicationContext)
        val widgetStore = SanctuaryWidgetPrefsStore(applicationContext)
        val bibleModules = rememberOrLoadBibleModules(applicationContext)

        setContent {
            val appDisplay by settingsRepo.displaySettingsFlow.collectAsStateWithLifecycle(
                initialValue = DisplaySettings()
            )
            var loaded by remember { mutableStateOf(false) }
            var draftConfig by remember { mutableStateOf(SanctuaryWidgetConfig.defaultFor(kind)) }
            var saving by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(appWidgetId, kind) {
                draftConfig = widgetStore.loadConfig(appWidgetId, kind)
                loaded = true
            }

            LaunchedEffect(appDisplay.isDark) {
                if (appDisplay.isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    )
                }
            }

            SanctuaryTheme(displaySettings = appDisplay) {
                val palette = LocalSanctuaryColors.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .sanctuaryMeshBackground(palette, appDisplay.glassEnabled)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (!loaded) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SanctuaryPageHeader(
                                title = "Widget anpassen",
                                subtitle = kind.title
                            )

                            SanctuaryUnifiedActionBar(
                                onBack = { finish() },
                                backTestTag = "widget_config_cancel",
                                scrollableCenter = true
                            ) {
                                // Group 1: Widget Identifier & Size Info
                                SanctuaryGlassPill(containerColor = palette.surfaceFloating) {
                                    SanctuaryPillTabItem(
                                        label = "ID #$appWidgetId · ${kind.defaultSizeHint}",
                                        selected = false,
                                        onClick = {}
                                    )
                                }

                                // Group 2: Reset & Save Actions
                                SanctuaryGlassPill(containerColor = palette.surface) {
                                    SanctuaryGlassIconButton(
                                        icon = Icons.Outlined.RestartAlt,
                                        contentDescription = "Zurücksetzen",
                                        onClick = { draftConfig = SanctuaryWidgetConfig.defaultFor(kind) },
                                        size = 34.dp,
                                        iconSize = 17.dp,
                                        standalone = false
                                    )
                                    SanctuaryGlassIconButton(
                                        icon = Icons.Outlined.Check,
                                        contentDescription = "Speichern",
                                        enabled = !saving,
                                        active = true,
                                        tint = palette.accent,
                                        onClick = {
                                            saving = true
                                            scope.launch {
                                                widgetStore.saveConfig(appWidgetId, kind, draftConfig)
                                                SanctuaryWidgetUpdater.updateInstance(applicationContext, kind, appWidgetId)
                                                val okIntent = Intent().putExtra(
                                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                    appWidgetId
                                                )
                                                setResult(Activity.RESULT_OK, okIntent)
                                                finish()
                                            }
                                        },
                                        size = 34.dp,
                                        iconSize = 18.dp,
                                        standalone = false,
                                        modifier = Modifier.testTag("widget_config_save")
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                WidgetLivePreviewCard(
                                    config = draftConfig,
                                    appDisplay = appDisplay,
                                    bibleModules = bibleModules
                                )
                                WidgetConfigEditorControls(
                                    config = draftConfig,
                                    onChange = { draftConfig = it },
                                    bibleModules = bibleModules
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun resolveWidgetKind(appWidgetId: Int): SanctuaryWidgetKind {
        val explicit = intent?.getStringExtra(EXTRA_WIDGET_KIND)
        if (!explicit.isNullOrBlank()) return SanctuaryWidgetKind.fromId(explicit)

        val providerClass = runCatching {
            AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
        }.getOrNull().orEmpty()

        return when {
            providerClass.contains("QuickCapture", ignoreCase = true) -> SanctuaryWidgetKind.QUICK_CAPTURE
            providerClass.contains("Library", ignoreCase = true) -> SanctuaryWidgetKind.LIBRARY
            else -> SanctuaryWidgetKind.VERSE
        }
    }

    private fun rememberOrLoadBibleModules(ctx: android.content.Context): List<com.example.data.SqliteBibleModule> =
        runCatching { BibleLibraryManager(ctx).modulesFlow.value }.getOrDefault(emptyList())

    companion object {
        const val EXTRA_WIDGET_KIND = "sanctuary_widget_kind"
    }
}
