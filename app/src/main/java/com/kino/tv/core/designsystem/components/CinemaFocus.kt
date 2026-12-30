package com.kino.tv.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette

/**
 * Horizontal optical-anchor BringIntoViewSpec for 10-foot TV rows.
 * Only applied to horizontal LazyRows (never hijacking vertical hero scrolling).
 */
@OptIn(ExperimentalFoundationApi::class)
class HorizontalRowBringIntoViewSpec(
    private val leadingFraction: Float = 0.05f
) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        if (containerSize <= 0f) return 0f
        val targetLeading = containerSize * leadingFraction
        val maxLeading = (containerSize - size).coerceAtLeast(0f)
        val clamped = targetLeading.coerceIn(0f, maxLeading)
        return offset - clamped
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvideHorizontalRowAnchor(
    leadingFraction: Float = 0.05f,
    content: @Composable () -> Unit
) {
    val spec = remember(leadingFraction) { HorizontalRowBringIntoViewSpec(leadingFraction) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = content)
}

/**
 * Single-focus-target TV surface powered by native `androidx.tv.material3.Surface`.
 *
 * Eliminates the nested `.clickable().focusable()` double-focus bug and `Modifier.composed`
 * subcomposition overhead so D-pad arrows + OK/Enter respond instantaneously at 60 FPS on
 * low-end Fire TV Stick hardware.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KinoTvSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(KinoMetrics.CardCorner),
    containerColor: Color = KinoPalette.Surface1,
    focusedContainerColor: Color = KinoPalette.FocusSurface,
    contentColor: Color = KinoPalette.InkPrimary,
    focusedContentColor: Color = KinoPalette.OnFocusSurface,
    borderColor: Color = KinoPalette.Hairline,
    focusedBorderColor: Color = KinoPalette.FocusSurface,
    borderWidth: Dp = 1.dp,
    focusedBorderWidth: Dp = 2.5.dp,
    focusedScale: Float = 1.035f,
    borderInset: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = focusedScale),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = containerColor,
            contentColor = contentColor,
            focusedContainerColor = focusedContainerColor,
            focusedContentColor = focusedContentColor,
            pressedContainerColor = focusedContainerColor,
            pressedContentColor = focusedContentColor
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (borderWidth > 0.dp && borderColor != Color.Transparent) {
                Border(border = BorderStroke(borderWidth, borderColor), shape = shape)
            } else {
                Border.None
            },
            focusedBorder = Border(
                border = BorderStroke(focusedBorderWidth, focusedBorderColor),
                inset = borderInset,
                shape = shape
            )
        ),
        content = { content() }
    )
}
