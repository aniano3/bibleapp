package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class PlacedWidgetInstance(
    val appWidgetId: Int,
    val kind: SanctuaryWidgetKind,
    val config: SanctuaryWidgetConfig
)

object SanctuaryWidgetUpdater {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var debouncedJob: Job? = null

    fun scheduleUpdateAll(context: Context, delayMs: Long = 600L) {
        val appCtx = context.applicationContext
        debouncedJob?.cancel()
        debouncedJob = scope.launch {
            delay(delayMs)
            updateAllNow(appCtx)
        }
    }

    suspend fun updateAllNow(context: Context) {
        val appCtx = context.applicationContext
        runCatching { SanctuaryVerseWidget().updateAll(appCtx) }
        runCatching { SanctuaryQuickCaptureWidget().updateAll(appCtx) }
        runCatching { SanctuaryLibraryWidget().updateAll(appCtx) }
    }

    suspend fun updateInstance(
        context: Context,
        kind: SanctuaryWidgetKind,
        appWidgetId: Int
    ) {
        val appCtx = context.applicationContext
        val manager = GlanceAppWidgetManager(appCtx)
        val glanceId = runCatching { manager.getGlanceIdBy(appWidgetId) }.getOrNull()
        val widget = when (kind) {
            SanctuaryWidgetKind.VERSE -> SanctuaryVerseWidget()
            SanctuaryWidgetKind.QUICK_CAPTURE -> SanctuaryQuickCaptureWidget()
            SanctuaryWidgetKind.LIBRARY -> SanctuaryLibraryWidget()
        }
        if (glanceId != null) {
            widget.update(appCtx, glanceId)
        } else {
            widget.updateAll(appCtx)
        }
    }

    suspend fun listPlacedWidgets(context: Context): List<PlacedWidgetInstance> {
        val appCtx = context.applicationContext
        val awm = AppWidgetManager.getInstance(appCtx)
        val store = SanctuaryWidgetPrefsStore(appCtx)
        val out = mutableListOf<PlacedWidgetInstance>()

        val mapping = listOf(
            SanctuaryWidgetKind.VERSE to SanctuaryVerseWidgetReceiver::class.java,
            SanctuaryWidgetKind.QUICK_CAPTURE to SanctuaryQuickCaptureWidgetReceiver::class.java,
            SanctuaryWidgetKind.LIBRARY to SanctuaryLibraryWidgetReceiver::class.java
        )
        mapping.forEach { (kind, receiverClass) ->
            val ids = awm.getAppWidgetIds(ComponentName(appCtx, receiverClass))
            ids.forEach { id ->
                out.add(
                    PlacedWidgetInstance(
                        appWidgetId = id,
                        kind = kind,
                        config = store.loadConfig(id, kind)
                    )
                )
            }
        }
        return out
    }

    suspend fun requestPinWidget(
        context: Context,
        kind: SanctuaryWidgetKind
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val appCtx = context.applicationContext
        val awm = AppWidgetManager.getInstance(appCtx)
        if (!awm.isRequestPinAppWidgetSupported) return false
        val manager = GlanceAppWidgetManager(appCtx)
        return runCatching {
            when (kind) {
                SanctuaryWidgetKind.VERSE -> manager.requestPinGlanceAppWidget(
                    receiver = SanctuaryVerseWidgetReceiver::class.java,
                    preview = SanctuaryVerseWidget(),
                    previewState = DpSize(280.dp, 160.dp)
                )
                SanctuaryWidgetKind.QUICK_CAPTURE -> manager.requestPinGlanceAppWidget(
                    receiver = SanctuaryQuickCaptureWidgetReceiver::class.java,
                    preview = SanctuaryQuickCaptureWidget(),
                    previewState = DpSize(280.dp, 120.dp)
                )
                SanctuaryWidgetKind.LIBRARY -> manager.requestPinGlanceAppWidget(
                    receiver = SanctuaryLibraryWidgetReceiver::class.java,
                    preview = SanctuaryLibraryWidget(),
                    previewState = DpSize(280.dp, 220.dp)
                )
            }
        }.getOrDefault(false)
    }
}
