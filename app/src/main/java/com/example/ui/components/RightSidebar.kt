package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material3.Surface
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.rememberTonalPressColor

/** Ein Eintrag in der rechten Kontext-Sidebar. */
data class RightSidebarItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val dotColor: Color? = null,
    val badgeText: String? = null,
    val showZeroBadge: Boolean = false,
    val onClick: () -> Unit
)

/** Von einer Leseansicht veröffentlichte Kontextfunktionen. */
data class RightSidebarSpec(
    val title: String,
    val subtitle: String,
    val sections: List<Pair<String, List<RightSidebarItem>>>,
    val footerLabel: String? = null,
    val onFooterClick: (() -> Unit)? = null
)

/** Brücke zwischen App-Chrome und der aktuell sichtbaren Leseansicht. */
class RightSidebarController {
    var spec by mutableStateOf<RightSidebarSpec?>(null)
        private set

    /**
     * Leichtgewichtiges Flag für Header und Layout: ändert sich nur, wenn der Kontext
     * tatsächlich kommt/geht — nicht bei jedem neuen Spec-Objekt einer Leseansicht.
     */
    var hasSpec by mutableStateOf(false)
        private set

    var openRequestToken by mutableIntStateOf(0)
        private set

    /**
     * Aktionsleiste der aktuell sichtbaren Unterseite (früher inline unterm Titel).
     * Jede Untertseite, die [SanctuaryUnifiedActionBar] nutzt, landet automatisch hier.
     */
    var inlineBar by mutableStateOf<(@Composable () -> Unit)?>(null)
        private set

    /** Filter-/Sortier-/Ansicht-Steuerung der aktuellen Unterseite. */
    var controlsBar by mutableStateOf<(@Composable () -> Unit)?>(null)
        private set

    fun publishControls(bar: (@Composable () -> Unit)?) {
        if (controlsBar !== bar) controlsBar = bar
        refreshHas()
    }

    fun publish(newSpec: RightSidebarSpec?) {
        if (spec !== newSpec) spec = newSpec
        refreshHas()
    }

    fun publishBar(bar: (@Composable () -> Unit)?) {
        if (inlineBar !== bar) inlineBar = bar
        refreshHas()
    }

    private fun refreshHas() {
        val has = spec != null || inlineBar != null || controlsBar != null
        if (hasSpec != has) hasSpec = has
    }

    fun requestOpen() {
        openRequestToken += 1
    }
}

/**
 * Symmetrisches Gegenstück zur linken Sidebar: gleiche Breite, Farben, Typografie, Zeilenhöhe
 * und Hairlines, nur von rechts einschiebend.
 */
@Composable
fun SanctuaryRightSidebarContent(
    title: String,
    subtitle: String,
    sections: List<Pair<String, List<RightSidebarItem>>>,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    footerLabel: String? = null,
    onFooterClick: (() -> Unit)? = null,
    panelWidth: Dp = 274.dp
) {
    val palette = LocalSanctuaryColors.current
    val hairline = palette.border.copy(alpha = 0.65f)
    val totalRows = remember(sections) { sections.sumOf { it.second.size } }

    Column(
        modifier = modifier
            .width(panelWidth)
            .fillMaxHeight()
            .background(palette.surface)
            .statusBarsPadding()
            .testTag("sanctuary_right_sidebar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceFloating)
                        .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            letterSpacing = (-0.2).sp,
                            color = palette.text
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = palette.muted,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            SanctuaryGlassIconButton(
                icon = Icons.Outlined.KeyboardDoubleArrowRight,
                contentDescription = "Rechte Sidebar ausblenden",
                standalone = false,
                tint = palette.muted,
                onClick = onCollapse,
                modifier = Modifier.testTag("right_sidebar_collapse_button")
            )
        }

        HorizontalDivider(color = hairline, thickness = 0.5.dp)

        val expandedSections = remember(title, sections.size) {
            androidx.compose.runtime.mutableStateMapOf<String, Boolean>().apply {
                sections.forEach { (secTitle, _) ->
                    if (secTitle.isNotBlank()) put(secTitle, true)
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            if (totalRows == 0) {
                Text(
                    text = "In dieser Ansicht gibt es keine Zusatzfunktionen.",
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.muted),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                )
            }
            sections.forEachIndexed { idx, (sectionTitle, items) ->
                if (items.isNotEmpty()) {
                    val isCollapsible = sectionTitle.isNotBlank() && sections.size > 1
                    val isExpanded = if (isCollapsible) expandedSections[sectionTitle] ?: (idx == 0) else true
                    if (sectionTitle.isNotBlank()) {
                        RightSidebarSectionHeader(
                            title = sectionTitle,
                            collapsible = isCollapsible,
                            expanded = isExpanded,
                            onToggle = { expandedSections[sectionTitle] = !isExpanded }
                        )
                    }
                    AnimatedVisibility(visible = isExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            items.forEach { item -> RightSidebarNavRow(item, onClose = onCollapse) }
                        }
                    }
                }
            }
        }

        if (footerLabel != null && onFooterClick != null) {
            HorizontalDivider(color = hairline, thickness = 0.5.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius))
                    .clickable(onClick = onFooterClick)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("right_sidebar_footer"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(palette.muted.copy(alpha = 0.45f))
                )
                Text(
                    text = footerLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Rechte Drawer-Variante für schmale Screens: exakt gespiegelt zur linken[Material-Drawer]
 * (Scrim, Slide von rechts, Wisch-Geste nach rechts schließt, Tippen auf Scrim schließt).
 */
@Composable
fun BoxScope.SanctuaryRightDrawerOverlay(
    visible: Boolean,
    controller: RightSidebarController,
    onDismiss: () -> Unit,
    panelWidth: Dp = 274.dp
) {
    val palette = LocalSanctuaryColors.current
    val density = LocalDensity.current
    val drawerWidth = panelWidth
    val widthPx = with(density) { drawerWidth.toPx() }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    // Scrim (fängt Tippen ab und schließt)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(120)),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (palette.isDark) 0.54f else 0.28f))
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                }
                .testTag("right_sidebar_scrim")
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(160)),
        exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(140)),
        modifier = Modifier.align(Alignment.CenterEnd)
    ) {
        val spec = controller.spec
        Surface(
            shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp),
            color = palette.surface,
            shadowElevation = 0.dp,
            modifier = Modifier
                .width(drawerWidth)
                .fillMaxHeight()
                .offset { IntOffset(dragOffset.roundToInt(), 0) }
                .pointerInput(widthPx) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragOffset = (dragOffset + dragAmount).coerceIn(0f, widthPx)
                        },
                        onDragEnd = {
                            if (dragOffset > widthPx * 0.18f) onDismiss()
                            dragOffset = 0f
                        },
                        onDragCancel = { dragOffset = 0f }
                    )
                }
                .testTag("right_sidebar_drawer")
        ) {
            when {
                spec != null -> {
                    SanctuaryRightSidebarContent(
                        title = spec.title,
                        subtitle = spec.subtitle,
                        sections = spec.sections,
                        footerLabel = spec.footerLabel,
                        onFooterClick = spec.onFooterClick,
                        onCollapse = onDismiss,
                        panelWidth = drawerWidth
                    )
                }
                controller.inlineBar != null || controller.controlsBar != null -> {
                    // Aktionsleiste der aktuellen Unterseite (früher inline unter dem Titel)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .testTag("right_sidebar_actions")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Aktionen",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = palette.muted,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp
                                )
                            )
                            SanctuaryGlassIconButton(
                                icon = Icons.Outlined.KeyboardDoubleArrowRight,
                                contentDescription = "Kontext-Sidebar ausblenden",
                                standalone = false,
                                tint = palette.muted,
                                onClick = onDismiss
                            )
                        }
                        HorizontalDivider(color = palette.border, thickness = 1.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            androidx.compose.runtime.CompositionLocalProvider(LocalSidebarListMode provides true) {
                                controller.controlsBar?.invoke()
                                if (controller.controlsBar != null && controller.inlineBar != null) {
                                    HorizontalDivider(color = palette.border, thickness = 1.dp)
                                }
                                controller.inlineBar?.invoke()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RightSidebarSectionHeader(
    title: String,
    collapsible: Boolean = false,
    expanded: Boolean = true,
    onToggle: () -> Unit = {}
) {
    val palette = LocalSanctuaryColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .then(if (collapsible) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                color = palette.muted,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.7.sp
            )
        )
        if (collapsible) {
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Einklappen" else "Ausklappen",
                tint = palette.muted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun RightSidebarNavRow(item: RightSidebarItem, onClose: () -> Unit) {
    val palette = LocalSanctuaryColors.current
    val interaction = remember { MutableInteractionSource() }
    val itemShape = RoundedCornerShape(SanctuaryControlTokens.ControlCornerRadius)
    val bgColor = rememberTonalPressColor(baseColor = Color.Transparent, interactionSource = interaction)
    val showBadge = !item.badgeText.isNullOrBlank() && (item.badgeText != "0" || item.showZeroBadge)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
            .clip(itemShape)
            .background(bgColor)
            .clickable(interactionSource = interaction, indication = null) {
                item.onClick()
                onClose()
            }
            .padding(horizontal = 8.dp)
            .testTag("right_sidebar_item_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = item.dotColor ?: palette.muted,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = item.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = palette.text,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            ),
            modifier = Modifier.weight(1f)
        )
        if (showBadge) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.surfaceFloating)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.badgeText.orEmpty(),
                    maxLines = 1,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = palette.muted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                )
            }
        }
    }
}

/** Veröffentlicht eine Steuerungs-Leiste (Suche, Filter, Sortierung, Ansicht) in die Kontext-Sidebar. */
@Composable
fun PublishControlsToSidebar(content: @Composable () -> Unit) {
    val controller = LocalRightSidebarController.current
    androidx.compose.runtime.SideEffect { controller?.publishControls(content) }
    androidx.compose.runtime.DisposableEffect(controller) {
        onDispose { controller?.publishControls(null) }
    }
}
