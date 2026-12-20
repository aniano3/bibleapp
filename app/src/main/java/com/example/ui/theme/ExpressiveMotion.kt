package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * Calm, critically-damped Motion & Shape Token System for Sanctuary (Tonal Paperism).
 *
 * Transitions settle smoothly with gentle tonal surface shifts and soft 18dp-24dp geometry,
 * avoiding harsh bounce or jarring scale snaps.
 */
object ExpressiveMotion {
    fun <T> fastSpatial(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 700f
    )

    fun <T> defaultSpatial(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 420f
    )

    fun <T> slowSpatial(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 260f
    )

    fun <T> fastEffects(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 900f
    )

    fun <T> defaultEffects(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 500f
    )
}

/**
 * Calm, refined Stationery Shape Scale (10dp - 14dp containers, crisp 8dp - 10dp buttons/inputs).
 */
val SanctuaryExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(14.dp)
)

/**
 * Gentle tonal surface shift on press — replaces harsh bounce/scale animations.
 */
@Composable
fun rememberTonalPressColor(
    baseColor: Color,
    interactionSource: InteractionSource,
    pressedTarget: Color? = null,
    isDark: Boolean = LocalSanctuaryColors.current.isDark
): Color {
    val palette = LocalSanctuaryColors.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val shiftColor = pressedTarget ?: when {
        isDark -> Color(0xFF37342F)
        palette.isSepia -> Color(0xFFD7CAB1)
        else -> Color(0xFFE1DDD4)
    }
    val target = if (isPressed) lerp(baseColor, shiftColor, 0.42f) else baseColor
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = ExpressiveMotion.fastEffects(),
        label = "tonalPressColor"
    )
    return animated
}
