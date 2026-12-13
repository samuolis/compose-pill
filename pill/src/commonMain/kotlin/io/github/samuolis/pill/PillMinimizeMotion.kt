package io.github.samuolis.pill

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp

/** Animate once per bar. Share the result with the surface, indicator, items and adjacent action. */
@Composable
fun animatePillMinimizeProgress(minimized: Boolean, motionEnabled: Boolean = true): Float {
    val target = if (minimized) 1f else 0f
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = if (motionEnabled) spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ) else snap(),
        label = "pill-minimize",
    )
    return if (motionEnabled) animated.coerceIn(0f, 1f) else target
}

/** Geometry for custom stacked bars. Progress runs from expanded (0) to compact (1). */
@Immutable
class PillMinimizeMotion(progress: Float, private val compactScale: Float = DefaultCompactScale) {
    init {
        require(compactScale in 0.75f..1f)
        require(progress.isFinite())
    }

    private val fraction = progress.coerceIn(0f, 1f)
    val scale = 1f - (1f - compactScale) * fraction
    val inset = scaled(4.dp)
    val itemHeight = scaled(56.dp)
    val barHeight = scaled(64.dp)
    val actionGap = lerp(12.dp, 4.dp, fraction)
    val actionSize = lerp(56.dp, (56.dp * compactScale).coerceAtLeast(48.dp), fraction)
    val labelAlpha = (1f - fraction / 0.4f).coerceIn(0f, 1f)
    val offsets = PillStackedOffsets(
        icon = lerp(7.dp, (56.dp * compactScale - 24.dp) / 2, fraction),
        label = 32.dp,
    )

    fun scaled(expanded: Dp): Dp = lerp(expanded, expanded * compactScale, fraction)

    companion object {
        const val DefaultCompactScale = 0.8f
        val DefaultScrollThreshold = 32.dp
    }
}
