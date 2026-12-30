package com.kino.tv.core.designsystem.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette

/**
 * Optical-anchor BringIntoViewSpec for 10-foot TV rails and vertical feeds.
 * Smoothly glides the focused item toward a consistent anchor (Apple TV / Infuse feel)
 * instead of waiting until the focus hits the screen edge.
 */
@OptIn(ExperimentalFoundationApi::class)
class FixedAnchorBringIntoViewSpec(
    private val anchorFraction: Float = 0.08f
) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        if (containerSize <= 0f) return 0f
        val targetLeading = containerSize * anchorFraction
        val maxLeading = (containerSize - size).coerceAtLeast(0f)
        val clampedTarget = targetLeading.coerceIn(0f, maxLeading)
        return offset - clampedTarget
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvideCinemaScrollAnchor(
    anchorFraction: Float = 0.08f,
    content: @Composable () -> Unit
) {
    val spec = remember(anchorFraction) { FixedAnchorBringIntoViewSpec(anchorFraction) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}

/**
 * Signature NOCTURNE "Double-Bezel" cinema focus choreography:
 * - Restrained 1.045x scale (never jarring)
 * - Outer 2dp warm alabaster keyline separated from the artwork by an inner 2dp obsidian gap,
 *   guaranteeing crisp contrast on both pitch-black and bright-white posters with zero shadow blur cost.
 */
fun Modifier.cinemaFocusBezel(
    isFocused: Boolean,
    cornerRadius: Dp = KinoMetrics.CardCorner,
    scaleTarget: Float = 1.045f,
    outerColor: Color = KinoPalette.FocusSurface,
    innerGapColor: Color = KinoPalette.Canvas
): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (isFocused) scaleTarget else 1f,
        animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
        label = "kino_focus_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            if (isFocused) {
                val outerStrokePx = 2.2.dp.toPx()
                val innerGapPx = 2.dp.toPx()
                val radiusPx = cornerRadius.toPx()

                // Inner obsidian separation gap
                val innerInset = outerStrokePx + innerGapPx / 2f
                drawRoundRect(
                    color = innerGapColor,
                    topLeft = Offset(innerInset, innerInset),
                    size = Size(size.width - innerInset * 2f, size.height - innerInset * 2f),
                    cornerRadius = CornerRadius((radiusPx - innerInset).coerceAtLeast(0f)),
                    style = Stroke(width = innerGapPx)
                )

                // Outer crisp warm alabaster keyline
                val outerInset = outerStrokePx / 2f
                drawRoundRect(
                    color = outerColor,
                    topLeft = Offset(outerInset, outerInset),
                    size = Size(size.width - outerInset * 2f, size.height - outerInset * 2f),
                    cornerRadius = CornerRadius(radiusPx),
                    style = Stroke(width = outerStrokePx)
                )
            }
        }
}
