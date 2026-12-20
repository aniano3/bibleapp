package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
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

class SanctuaryQuickCaptureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SanctuaryQuickCaptureWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            SanctuaryWidgetPrefsStore(appCtx).deleteConfigs(appWidgetIds)
        }
    }
}

private data class QuickWidgetActionItem(
    val label: String,
    val iconRes: Int,
    val dotColor: Color,
    val intent: Intent
)

class SanctuaryQuickCaptureWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appCtx = context.applicationContext
        val appWidgetId = runCatching {
            GlanceAppWidgetManager(appCtx).getAppWidgetId(id)
        }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        val store = SanctuaryWidgetPrefsStore(appCtx)
        val config = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            store.loadConfig(appWidgetId, SanctuaryWidgetKind.QUICK_CAPTURE)
        } else {
            store.loadDefaultTemplate(SanctuaryWidgetKind.QUICK_CAPTURE)
        }

        val display = WidgetDataProvider.loadDisplaySettings(appCtx)
        val entriesCount = WidgetDataProvider.loadEntriesCount(appCtx)
        val palette = WidgetThemeResolver.resolve(config, display)

        provideContent {
            QuickCaptureWidgetContent(
                context = appCtx,
                appWidgetId = appWidgetId,
                config = config,
                entriesCount = entriesCount,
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
            setTextViewText(android.R.id.text1, "Sanctuary Schnellzugriff")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }
}

@Composable
private fun QuickCaptureWidgetContent(
    context: Context,
    appWidgetId: Int,
    config: SanctuaryWidgetConfig,
    entriesCount: Int,
    palette: WidgetResolvedPalette
) {
    val size = LocalSize.current
    val showTwoRows = size.height >= 128.dp && config.quickPreset == QuickWidgetPreset.ALL
    val actions = buildQuickActions(context, config.quickPreset)

    WidgetFrostedContainer(config = config, palette = palette) {
        if (config.showHeader && size.height >= 92.dp) {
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
                        text = "Sanctuary",
                        style = TextStyle(
                            color = palette.textProvider(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    if (config.showMetadata) {
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            text = "· $entriesCount Einträge",
                            style = TextStyle(
                                color = palette.mutedProvider(),
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
                if (config.showActions && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    Box(
                        modifier = GlanceModifier
                            .size(26.dp)
                            .cornerRadius(999.dp)
                            .background(palette.pillBgProvider())
                            .clickable(openWidgetConfigAction(context, appWidgetId, SanctuaryWidgetKind.QUICK_CAPTURE)),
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
            Spacer(GlanceModifier.height(8.dp))
        }

        if (showTwoRows) {
            val topRow = actions.take(4)
            val bottomRow = actions.drop(4).take(4)
            Column(
                modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickActionRow(items = topRow, config = config, palette = palette, modifier = GlanceModifier.defaultWeight())
                if (bottomRow.isNotEmpty()) {
                    Spacer(GlanceModifier.height(8.dp))
                    QuickActionRow(items = bottomRow, config = config, palette = palette, modifier = GlanceModifier.defaultWeight())
                }
            }
        } else {
            val singleRowCount = if (size.width < 220.dp) 3 else 4
            QuickActionRow(
                items = actions.take(singleRowCount),
                config = config,
                palette = palette,
                modifier = GlanceModifier.defaultWeight()
            )
        }
    }
}

@Composable
private fun QuickActionRow(
    items: List<QuickWidgetActionItem>,
    config: SanctuaryWidgetConfig,
    palette: WidgetResolvedPalette,
    modifier: GlanceModifier = GlanceModifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { idx, item ->
            if (idx > 0) Spacer(GlanceModifier.width(7.dp))
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .cornerRadius(14.dp)
                    .background(palette.pillBgProvider())
                    .clickable(actionStartActivity(item.intent))
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        provider = ImageProvider(item.iconRes),
                        contentDescription = item.label,
                        colorFilter = ColorFilter.tint(widgetColor(item.dotColor, item.dotColor)),
                        modifier = GlanceModifier.size(18.dp)
                    )
                    if (config.quickShowLabels) {
                        Spacer(GlanceModifier.height(3.dp))
                        Text(
                            text = item.label,
                            style = TextStyle(
                                color = palette.textProvider(),
                                fontSize = config.fontSizeSp.coerceIn(10, 15).sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = config.fontStyle.toGlanceFontFamily()
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun buildQuickActions(context: Context, preset: QuickWidgetPreset): List<QuickWidgetActionItem> {
    val dream = QuickWidgetActionItem(
        label = "+ Traum",
        iconRes = R.drawable.ic_widget_dream,
        dotColor = WidgetThemeResolver.domainDotColor(DomainType.TRAUM),
        intent = WidgetDeepLinks.newEntry(context, DomainType.TRAUM)
    )
    val impression = QuickWidgetActionItem(
        label = "+ Eindruck",
        iconRes = R.drawable.ic_widget_impression,
        dotColor = WidgetThemeResolver.domainDotColor(DomainType.EINDRUCK),
        intent = WidgetDeepLinks.newEntry(context, DomainType.EINDRUCK)
    )
    val vision = QuickWidgetActionItem(
        label = "+ Gesicht",
        iconRes = R.drawable.ic_widget_vision,
        dotColor = WidgetThemeResolver.domainDotColor(DomainType.GESICHT),
        intent = WidgetDeepLinks.newEntry(context, DomainType.GESICHT)
    )
    val sermon = QuickWidgetActionItem(
        label = "+ Predigt",
        iconRes = R.drawable.ic_widget_sermon,
        dotColor = WidgetThemeResolver.domainDotColor(DomainType.PREDIGT),
        intent = WidgetDeepLinks.newEntry(context, DomainType.PREDIGT)
    )
    val bibleNote = QuickWidgetActionItem(
        label = "+ Notiz",
        iconRes = R.drawable.ic_widget_add,
        dotColor = WidgetThemeResolver.domainDotColor(DomainType.BIBELNOTIZ),
        intent = WidgetDeepLinks.newEntry(context, DomainType.BIBELNOTIZ)
    )
    val journal = QuickWidgetActionItem(
        label = "+ Journal",
        iconRes = R.drawable.ic_widget_journal,
        dotColor = WidgetThemeResolver.domainDotColor(DomainType.JOURNAL),
        intent = WidgetDeepLinks.newEntry(context, DomainType.JOURNAL)
    )
    val bibleIndex = QuickWidgetActionItem(
        label = "Bibel",
        iconRes = R.drawable.ic_widget_book,
        dotColor = Color(0xFF0D9488),
        intent = WidgetDeepLinks.openBibleIndex(context)
    )
    val explorer = QuickWidgetActionItem(
        label = "Bibleraten",
        iconRes = R.drawable.ic_widget_dice,
        dotColor = Color(0xFF0F766E),
        intent = WidgetDeepLinks.openBibleExplorer(context)
    )
    val bookmarks = QuickWidgetActionItem(
        label = "Merker",
        iconRes = R.drawable.ic_widget_bookmark,
        dotColor = Color(0xFFD97706),
        intent = WidgetDeepLinks.openBookmarks(context)
    )

    return when (preset) {
        QuickWidgetPreset.SPIRITUAL -> listOf(dream, impression, vision, sermon)
        QuickWidgetPreset.STUDY -> listOf(bibleNote, bibleIndex, explorer, bookmarks)
        QuickWidgetPreset.ALL -> listOf(dream, impression, bibleNote, sermon, vision, journal, explorer, bookmarks)
    }
}
