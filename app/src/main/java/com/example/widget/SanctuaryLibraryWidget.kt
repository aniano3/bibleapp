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
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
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
import androidx.glance.text.TextStyle
import com.example.R
import com.example.data.DomainType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SanctuaryLibraryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SanctuaryLibraryWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            SanctuaryWidgetPrefsStore(appCtx).deleteConfigs(appWidgetIds)
        }
    }
}

class RefreshLibraryWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        SanctuaryLibraryWidget().update(context.applicationContext, glanceId)
    }
}

class SanctuaryLibraryWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appCtx = context.applicationContext
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(appCtx).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        val store = SanctuaryWidgetPrefsStore(appCtx)
        val config = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            store.loadConfig(appWidgetId, SanctuaryWidgetKind.LIBRARY)
        } else {
            store.loadDefaultTemplate(SanctuaryWidgetKind.LIBRARY)
        }

        val display = WidgetDataProvider.loadDisplaySettings(appCtx)
        val payload = WidgetDataProvider.loadLibraryPayload(appCtx, config)
        val palette = WidgetThemeResolver.resolve(config, display)

        provideContent {
            LibraryWidgetContent(
                context = appCtx,
                appWidgetId = appWidgetId,
                config = config,
                payload = payload,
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
            setTextViewText(android.R.id.text1, "Sanctuary Einträge konnten nicht geladen werden.")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }
}

@Composable
private fun LibraryWidgetContent(
    context: Context,
    appWidgetId: Int,
    config: SanctuaryWidgetConfig,
    payload: WidgetLibraryPayload,
    palette: WidgetResolvedPalette
) {
    WidgetFrostedContainer(config = config, palette = palette) {
        if (config.showHeader) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(WidgetDeepLinks.openHome(context))),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = config.libraryFilter.label,
                        style = TextStyle(
                            color = palette.textProvider(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    if (config.showMetadata) {
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            text = "(${payload.totalEntriesCount})",
                            style = TextStyle(
                                color = palette.mutedProvider(),
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }
                }

                if (config.showActions) {
                    Box(
                        modifier = GlanceModifier
                            .size(26.dp)
                            .cornerRadius(999.dp)
                            .background(palette.pillBgProvider())
                            .clickable(actionStartActivity(WidgetDeepLinks.newEntry(context, DomainType.BIBELNOTIZ))),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_add),
                            contentDescription = "Neuer Eintrag",
                            colorFilter = ColorFilter.tint(palette.accentProvider()),
                            modifier = GlanceModifier.size(15.dp)
                        )
                    }
                    Spacer(GlanceModifier.width(5.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(26.dp)
                            .cornerRadius(999.dp)
                            .background(palette.pillBgProvider())
                            .clickable(actionRunCallback<RefreshLibraryWidgetAction>()),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_refresh),
                            contentDescription = "Aktualisieren",
                            colorFilter = ColorFilter.tint(palette.mutedProvider()),
                            modifier = GlanceModifier.size(14.dp)
                        )
                    }
                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                        Spacer(GlanceModifier.width(5.dp))
                        Box(
                            modifier = GlanceModifier
                                .size(26.dp)
                                .cornerRadius(999.dp)
                                .background(palette.pillBgProvider())
                                .clickable(openWidgetConfigAction(context, appWidgetId, SanctuaryWidgetKind.LIBRARY)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_tune),
                                contentDescription = "Widget anpassen",
                                colorFilter = ColorFilter.tint(palette.mutedProvider()),
                                modifier = GlanceModifier.size(13.dp)
                            )
                        }
                    }
                }
            }
            Spacer(GlanceModifier.height(8.dp))
        }

        if (payload.items.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxWidth()
                    .clickable(actionStartActivity(WidgetDeepLinks.openHome(context))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Noch keine passenden Einträge vorhanden.\nTippe zum Öffnen von Sanctuary.",
                    style = TextStyle(
                        color = palette.mutedProvider(),
                        fontSize = 12.sp
                    )
                )
            }
        } else {
            LazyColumn(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxWidth()
            ) {
                items(
                    items = payload.items,
                    itemId = { it.entryId.hashCode().toLong() }
                ) { item ->
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .cornerRadius(12.dp)
                                .background(palette.pillBgProvider())
                                .clickable(actionStartActivity(WidgetDeepLinks.openEntry(context, item.entryId)))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val dotColor = WidgetThemeResolver.domainDotColor(item.domain)
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_dot),
                                contentDescription = item.domain.label,
                                colorFilter = ColorFilter.tint(widgetColor(dotColor, dotColor)),
                                modifier = GlanceModifier.size(8.dp)
                            )
                            Spacer(GlanceModifier.width(8.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = item.title,
                                    style = TextStyle(
                                        color = palette.textProvider(),
                                        fontSize = config.fontSizeSp.coerceIn(11, 20).sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = config.fontStyle.toGlanceFontFamily()
                                    ),
                                    maxLines = 1
                                )
                                if (config.showMetadata) {
                                    Text(
                                        text = item.subtitle,
                                        style = TextStyle(
                                            color = palette.mutedProvider(),
                                            fontSize = (config.fontSizeSp - 3).coerceIn(10, 14).sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                            if (item.pinned) {
                                Spacer(GlanceModifier.width(6.dp))
                                Image(
                                    provider = ImageProvider(R.drawable.ic_widget_star),
                                    contentDescription = "Angeheftet",
                                    colorFilter = ColorFilter.tint(palette.accentProvider()),
                                    modifier = GlanceModifier.size(12.dp)
                                )
                            }
                            if (config.showMetadata && item.progressPercent != null && item.progressPercent > 0) {
                                Spacer(GlanceModifier.width(6.dp))
                                Text(
                                    text = "${item.progressPercent}%",
                                    style = TextStyle(
                                        color = palette.accentProvider(),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
