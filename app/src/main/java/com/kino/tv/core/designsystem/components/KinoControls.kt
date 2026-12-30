package com.kino.tv.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.BlurHashDecoder
import com.kino.tv.core.domain.TechBadge

/**
 * High-contrast 10-foot pill CTA powered by a single native TV focus target (zero double-press).
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KinoPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    emphasized: Boolean = false
) {
    val pillShape = RoundedCornerShape(KinoMetrics.PillCorner)
    KinoTvSurface(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        shape = pillShape,
        containerColor = if (emphasized) KinoPalette.InkPrimary.copy(alpha = 0.85f) else KinoPalette.Surface2,
        focusedContainerColor = KinoPalette.FocusSurface,
        contentColor = if (emphasized) KinoPalette.OnFocusSurface else KinoPalette.InkPrimary,
        focusedContentColor = KinoPalette.OnFocusSurface,
        borderColor = if (emphasized) Color.Transparent else KinoPalette.Hairline,
        focusedBorderColor = KinoPalette.Brass,
        borderWidth = 1.dp,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.04f
    ) {
        val fg = LocalContentColor.current
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = KinoTheme.typography.labelButton.copy(color = fg),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact circular icon action with single native TV focus target.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KinoCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    KinoTvSurface(
        onClick = onClick,
        modifier = modifier.size(42.dp),
        shape = CircleShape,
        containerColor = if (active) KinoPalette.BrassWash else KinoPalette.Surface2,
        focusedContainerColor = KinoPalette.FocusSurface,
        contentColor = if (active) KinoPalette.Brass else KinoPalette.InkPrimary,
        focusedContentColor = KinoPalette.OnFocusSurface,
        borderColor = if (active) KinoPalette.BrassBorder else KinoPalette.Hairline,
        focusedBorderColor = KinoPalette.Brass,
        borderWidth = 1.dp,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.06f
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = LocalContentColor.current,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Restrained 10-foot filter / preset chip with single native TV focus target.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KinoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    countBadge: Int? = null
) {
    val pillShape = RoundedCornerShape(KinoMetrics.PillCorner)
    KinoTvSurface(
        onClick = onClick,
        modifier = modifier.height(34.dp),
        shape = pillShape,
        containerColor = if (selected) KinoPalette.BrassWash else KinoPalette.Surface1,
        focusedContainerColor = KinoPalette.FocusSurface,
        contentColor = if (selected) KinoPalette.Brass else KinoPalette.InkSecondary,
        focusedContentColor = KinoPalette.OnFocusSurface,
        borderColor = if (selected) KinoPalette.BrassBorder else KinoPalette.Hairline,
        focusedBorderColor = KinoPalette.FocusSurface,
        borderWidth = 1.dp,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.03f
    ) {
        val fg = LocalContentColor.current
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(34.dp)
                .padding(horizontal = 14.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
            } else if (selected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(fg)
                )
                Spacer(Modifier.width(7.dp))
            }

            Text(
                text = label,
                style = KinoTheme.typography.metaLine.copy(color = fg),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (countBadge != null && countBadge > 0) {
                Spacer(Modifier.width(7.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KinoPalette.Brass)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = countBadge.toString(),
                        style = KinoTheme.typography.techSpec.copy(color = KinoPalette.OnFocusSurface)
                    )
                }
            }
        }
    }
}

/**
 * Monospace technical specification row (`4K · DV · HEVC · ATMOS · EN/FR`).
 */
@Composable
fun TechBadgeRow(
    badges: List<TechBadge>,
    modifier: Modifier = Modifier
) {
    if (badges.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        badges.forEach { badge ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (badge.isAccent) KinoPalette.BrassWash else KinoPalette.Surface2)
                    .border(
                        width = 1.dp,
                        color = if (badge.isAccent) KinoPalette.BrassBorder else KinoPalette.Hairline,
                        shape = RoundedCornerShape(4.dp)
                    )
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = badge.label,
                    style = KinoTheme.typography.techSpec.copy(
                        color = if (badge.isAccent) KinoPalette.Brass else KinoPalette.InkSecondary
                    )
                )
            }
        }
    }
}

/**
 * GPU-friendly cinema backdrop:
 * - Single cached scrim pass (`drawWithCache`) instead of 3 stacked full-screen alpha Boxes
 * - Zero 60fps Brush allocations during focus movement
 * - Right-sized Coil request (960x540) to preserve Fire TV Stick RAM & GPU fill-rate
 */
@Composable
fun KinoAmbientBackdrop(
    imageUrl: String,
    blurHash: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ambientTint = remember(blurHash) {
        Color(BlurHashDecoder.extractAmbientColorArgb(blurHash))
    }
    val imageRequest = remember(imageUrl) {
        if (imageUrl.isBlank()) null else {
            ImageRequest.Builder(context)
                .data(imageUrl)
                .size(960, 540)
                .crossfade(220)
                .build()
        }
    }

    Box(
        modifier = modifier
            .background(KinoPalette.Canvas)
            .drawWithCache {
                val washBrush = Brush.radialGradient(
                    colors = listOf(
                        ambientTint.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.72f, size.height * 0.22f),
                    radius = size.width * 0.75f
                )
                onDrawBehind {
                    drawRect(washBrush)
                }
            }
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Single merged GPU scrim layer (left reading zone + bottom canvas blend)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val leftScrim = Brush.horizontalGradient(
                        0.0f to KinoPalette.Canvas.copy(alpha = 0.96f),
                        0.36f to KinoPalette.Canvas.copy(alpha = 0.76f),
                        0.66f to KinoPalette.Canvas.copy(alpha = 0.22f),
                        1.0f to KinoPalette.Canvas.copy(alpha = 0.12f)
                    )
                    val bottomScrim = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.50f to KinoPalette.Canvas.copy(alpha = 0.18f),
                        0.82f to KinoPalette.Canvas.copy(alpha = 0.88f),
                        1.0f to KinoPalette.Canvas
                    )
                    onDrawBehind {
                        drawRect(leftScrim)
                        drawRect(bottomScrim)
                    }
                }
        )
    }
}
