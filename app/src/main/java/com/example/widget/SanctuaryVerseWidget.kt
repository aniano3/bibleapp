package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.example.R
import com.example.data.BibleExplorerSavedVerse
import com.example.data.SettingsRepository
import com.example.domain.BibleParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SanctuaryVerseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SanctuaryVerseWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            SanctuaryWidgetPrefsStore(appCtx).deleteConfigs(appWidgetIds)
        }
    }
}

class RerollVerseAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val appCtx = context.applicationContext
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(appCtx).getAppWidgetId(glanceId)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val store = SanctuaryWidgetPrefsStore(appCtx)
            val cfg = store.loadConfig(appWidgetId, SanctuaryWidgetKind.VERSE)
            WidgetDataProvider.loadVersePayload(appCtx, appWidgetId, cfg, forceReroll = true)
        }
        SanctuaryVerseWidget().update(appCtx, glanceId)
    }
}

class SaveWidgetVerseAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val refLabel = parameters[KEY_REF].orEmpty().trim()
        val bookName = parameters[KEY_BOOK].orEmpty().trim()
        val chapter = parameters[KEY_CHAPTER] ?: 0
        val verseNum = parameters[KEY_VERSE] ?: 0
        val verseText = parameters[KEY_TEXT].orEmpty().trim()
        if (refLabel.isBlank() || bookName.isBlank() || chapter <= 0 || verseNum <= 0 || verseText.isBlank()) {
            return
        }
        val appCtx = context.applicationContext
        val settings = SettingsRepository(appCtx)
        val current = settings.bibleExplorerStateFlow.first()
        val exists = current.saved.any { it.refLabel == refLabel }
        val bookInfo = BibleParser.BOOK_BY_NAME[bookName]
        val nextSaved = if (exists) {
            current.saved.filterNot { it.refLabel == refLabel }
        } else {
            val item = BibleExplorerSavedVerse(
                refLabel = refLabel,
                bookName = bookName,
                myBibleNumber = bookInfo?.myBibleNumber ?: 0,
                testament = bookInfo?.testament ?: "nt",
                chapter = chapter,
                verse = verseNum,
                text = verseText,
                savedAt = System.currentTimeMillis()
            )
            listOf(item) + current.saved.filterNot { it.refLabel == refLabel }
        }
        settings.saveBibleExplorerState(current.copy(saved = nextSaved))
        SanctuaryVerseWidget().update(appCtx, glanceId)
    }

    companion object {
        val KEY_REF = ActionParameters.Key<String>("ref")
        val KEY_BOOK = ActionParameters.Key<String>("book")
        val KEY_CHAPTER = ActionParameters.Key<Int>("chapter")
        val KEY_VERSE = ActionParameters.Key<Int>("verse")
        val KEY_TEXT = ActionParameters.Key<String>("text")
    }
}

class SanctuaryVerseWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appCtx = context.applicationContext
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(appCtx).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        val store = SanctuaryWidgetPrefsStore(appCtx)
        val initialCfg = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            store.loadConfig(appWidgetId, SanctuaryWidgetKind.VERSE)
        } else {
            store.loadDefaultTemplate(SanctuaryWidgetKind.VERSE)
        }

        val (config, payload) = WidgetDataProvider.loadVersePayload(appCtx, appWidgetId, initialCfg, forceReroll = false)
        val display = WidgetDataProvider.loadDisplaySettings(appCtx)
        val savedRefs = SettingsRepository(appCtx).bibleExplorerStateFlow.first().saved.map { it.refLabel }.toSet()
        val isSaved = payload.refLabel in savedRefs
        val palette = WidgetThemeResolver.resolve(config, display)

        provideContent {
            VerseWidgetContent(
                context = appCtx,
                appWidgetId = appWidgetId,
                config = config,
                payload = payload,
                isSaved = isSaved,
                palette = palette
            )
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        val fallback = RemoteViews(context.packageName, android.R.layout.simple_list_item_1).apply {
            setTextViewText(android.R.id.text1, "Sanctuary Bibelvers konnte nicht geladen werden.")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }
}

@Composable
private fun VerseWidgetContent(
    context: Context,
    appWidgetId: Int,
    config: SanctuaryWidgetConfig,
    payload: WidgetVersePayload,
    isSaved: Boolean,
    palette: WidgetResolvedPalette
) {
    val size = LocalSize.current
    val compactHeight = size.height < 120.dp
    val openVerseIntent = if (payload.isEmptySaved) {
        WidgetDeepLinks.openBibleExplorer(context)
    } else {
        WidgetDeepLinks.openBibleRef(context, payload.bookName, payload.chapter, payload.verse)
    }
    val maxLines = when {
        compactHeight -> if (config.verseLength == WidgetVerseLength.SINGLE) 3 else 4
        config.verseLength == WidgetVerseLength.LONG_SECTION -> when {
            config.fontSizeSp >= 20 -> 10
            config.fontSizeSp >= 17 -> 13
            else -> 16
        }
        config.verseLength == WidgetVerseLength.SHORT_SECTION -> when {
            config.fontSizeSp >= 20 -> 7
            config.fontSizeSp >= 17 -> 9
            else -> 11
        }
        config.fontSizeSp >= 20 -> 4
        config.fontSizeSp >= 17 -> 5
        else -> 7
    }

    WidgetFrostedContainer(config = config, palette = palette) {
        if (config.showHeader && !compactHeight) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(openVerseIntent)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_book),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(palette.accentProvider()),
                        modifier = GlanceModifier.size(15.dp)
                    )
                    Spacer(GlanceModifier.width(6.dp))
                    Text(
                        text = if (config.verseSource == VerseWidgetSource.DAILY_ALL) "Tagesvers" else config.verseSource.label,
                        style = TextStyle(
                            color = palette.mutedProvider(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }

                if (config.showActions) {
                    Box(
                        modifier = GlanceModifier
                            .size(28.dp)
                            .cornerRadius(999.dp)
                            .background(palette.pillBgProvider())
                            .clickable(actionRunCallback<RerollVerseAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_refresh),
                            contentDescription = "Nächster Vers",
                            colorFilter = ColorFilter.tint(palette.textProvider()),
                            modifier = GlanceModifier.size(15.dp)
                        )
                    }
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                        Spacer(GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .size(28.dp)
                                .cornerRadius(999.dp)
                                .background(palette.pillBgProvider())
                                .clickable(openWidgetConfigAction(context, appWidgetId, SanctuaryWidgetKind.VERSE)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_tune),
                                contentDescription = "Widget anpassen",
                                colorFilter = ColorFilter.tint(palette.mutedProvider()),
                                modifier = GlanceModifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            Spacer(GlanceModifier.height(8.dp))
        }

        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxWidth()
                .clickable(actionStartActivity(openVerseIntent)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = if (config.centerAlignVerse) Alignment.CenterHorizontally else Alignment.Start
        ) {
            Text(
                text = payload.text,
                style = TextStyle(
                    color = palette.textProvider(),
                    fontSize = config.fontSizeSp.sp,
                    fontFamily = config.fontStyle.toGlanceFontFamily(),
                    textAlign = if (config.centerAlignVerse) TextAlign.Center else TextAlign.Start
                ),
                maxLines = maxLines
            )
        }

        Spacer(GlanceModifier.height(8.dp))

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openVerseIntent)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(999.dp)
                        .background(palette.pillBgProvider())
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    val labelText = if (config.showMetadata && payload.translation.isNotBlank()) {
                        "${payload.refLabel} · ${payload.translation}"
                    } else {
                        payload.refLabel
                    }
                    Text(
                        text = labelText,
                        style = TextStyle(
                            color = palette.accentProvider(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }

            if (config.showActions && !payload.isEmptySaved && payload.bookName.isNotBlank() && payload.chapter > 0) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(999.dp)
                        .background(palette.pillBgProvider())
                        .clickable(
                            actionRunCallback<SaveWidgetVerseAction>(
                                actionParametersOf(
                                    SaveWidgetVerseAction.KEY_REF to payload.refLabel,
                                    SaveWidgetVerseAction.KEY_BOOK to payload.bookName,
                                    SaveWidgetVerseAction.KEY_CHAPTER to payload.chapter,
                                    SaveWidgetVerseAction.KEY_VERSE to payload.verse,
                                    SaveWidgetVerseAction.KEY_TEXT to payload.text
                                )
                            )
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_bookmark),
                            contentDescription = if (isSaved) "Gemerkt" else "Merken",
                            colorFilter = ColorFilter.tint(
                                if (isSaved) palette.accentProvider() else palette.mutedProvider()
                            ),
                            modifier = GlanceModifier.size(13.dp)
                        )
                        if (size.width >= 230.dp) {
                            Spacer(GlanceModifier.width(4.dp))
                            Text(
                                text = if (isSaved) "Gemerkt" else "Merken",
                                style = TextStyle(
                                    color = if (isSaved) palette.accentProvider() else palette.mutedProvider(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (compactHeight && config.showActions) {
                Spacer(GlanceModifier.width(6.dp))
                Box(
                    modifier = GlanceModifier
                        .size(26.dp)
                        .cornerRadius(999.dp)
                        .background(palette.pillBgProvider())
                        .clickable(actionRunCallback<RerollVerseAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = "Nächster Vers",
                        colorFilter = ColorFilter.tint(palette.textProvider()),
                        modifier = GlanceModifier.size(14.dp)
                    )
                }
            }
        }
    }
}
