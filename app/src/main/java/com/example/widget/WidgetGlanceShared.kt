package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontFamily
import androidx.glance.unit.ColorProvider

internal fun widgetColor(light: Color, dark: Color): ColorProvider =
    DayNightColorProvider(day = light, night = dark)

internal fun WidgetResolvedPalette.bgProvider(): ColorProvider =
    widgetColor(lightBg, darkBg)

internal fun WidgetResolvedPalette.textProvider(): ColorProvider =
    widgetColor(lightText, darkText)

internal fun WidgetResolvedPalette.mutedProvider(): ColorProvider =
    widgetColor(lightMuted, darkMuted)

internal fun WidgetResolvedPalette.accentProvider(): ColorProvider =
    widgetColor(lightAccent, darkAccent)

internal fun WidgetResolvedPalette.pillBgProvider(): ColorProvider =
    widgetColor(lightPillBg, darkPillBg)

internal fun WidgetResolvedPalette.dividerProvider(): ColorProvider =
    widgetColor(lightDivider, darkDivider)

internal fun WidgetFontStyle.toGlanceFontFamily(): FontFamily = when (this) {
    WidgetFontStyle.SERIF -> FontFamily.Serif
    WidgetFontStyle.SANS -> FontFamily.SansSerif
}

internal fun openWidgetConfigAction(
    context: Context,
    appWidgetId: Int,
    kind: SanctuaryWidgetKind
) = actionStartActivity(
    Intent(context, WidgetConfigActivity::class.java).apply {
        action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
        data = Uri.parse("sanctuary://widget_config/${kind.id}/$appWidgetId")
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        putExtra(WidgetConfigActivity.EXTRA_WIDGET_KIND, kind.id)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
)

@Composable
internal fun WidgetFrostedContainer(
    config: SanctuaryWidgetConfig,
    palette: WidgetResolvedPalette,
    content: @Composable ColumnScope.() -> Unit
) {
    val cornerDp = config.cornerStyle.radiusDp.dp
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(cornerDp)
            .background(palette.bgProvider()),
        contentAlignment = Alignment.TopStart
    ) {
        if (palette.borderDrawableRes != null) {
            Image(
                provider = ImageProvider(palette.borderDrawableRes),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = GlanceModifier.fillMaxSize()
            )
        }
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            content = content
        )
    }
}
