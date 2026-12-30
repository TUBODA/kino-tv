package com.kino.tv.core.designsystem.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.BlurHashDecoder
import com.kino.tv.core.domain.TechBadge

/**
 * High-contrast 10-foot pill CTA.
 * Rests quietly in obsidian surface or warm alabaster (emphasized), and snaps cleanly to
 * high-contrast alabaster + obsidian ink on D-pad focus.
 */
@Composable
fun KinoPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    emphasized: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.04f else 1f,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "pill_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isFocused -> KinoPalette.FocusSurface
            emphasized -> KinoPalette.InkPrimary.copy(alpha = 0.88f)
            else -> KinoPalette.Surface2
        },
        animationSpec = tween(150),
        label = "pill_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            isFocused || emphasized -> KinoPalette.OnFocusSurface
            else -> KinoPalette.InkPrimary
        },
        animationSpec = tween(150),
        label = "pill_fg"
    )
    val borderColor = when {
        isFocused -> KinoPalette.FocusSurface
        emphasized -> Color.Transparent
        else -> KinoPalette.Hairline
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(42.dp)
            .clip(RoundedCornerShape(KinoMetrics.PillCorner))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(KinoMetrics.PillCorner))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 20.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = KinoTheme.typography.labelButton.copy(color = fgColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Compact focusable circular icon action (Favorite, Mark Watched, Audio, Info).
 */
@Composable
fun KinoCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = tween(150),
        label = "circle_scale"
    )
    val bgColor = when {
        isFocused -> KinoPalette.FocusSurface
        active -> KinoPalette.BrassWash
        else -> KinoPalette.Surface2
    }
    val iconColor = when {
        isFocused -> KinoPalette.OnFocusSurface
        active -> KinoPalette.Brass
        else -> KinoPalette.InkPrimary
    }
    val borderColor = when {
        isFocused -> KinoPalette.FocusSurface
        active -> KinoPalette.BrassBorder
        else -> KinoPalette.Hairline
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(42.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Restrained 10-foot filter / preset chip used in the Sticky Library Ribbon and Facet Drawer.
 */
@Composable
fun KinoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    countBadge: Int? = null
) {
    var isFocused by remember { mutableStateOf(false) }
    val bgColor = when {
        isFocused -> KinoPalette.FocusSurface
        selected -> KinoPalette.BrassWash
        else -> KinoPalette.Surface1
    }
    val fgColor = when {
        isFocused -> KinoPalette.OnFocusSurface
        selected -> KinoPalette.Brass
        else -> KinoPalette.InkSecondary
    }
    val borderColor = when {
        isFocused -> KinoPalette.FocusSurface
        selected -> KinoPalette.BrassBorder
        else -> KinoPalette.Hairline
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(KinoMetrics.PillCorner))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(KinoMetrics.PillCorner))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 14.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
        } else if (selected && !isFocused) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(KinoPalette.Brass)
            )
            Spacer(Modifier.width(7.dp))
        }

        Text(
            text = label,
            style = KinoTheme.typography.metaLine.copy(color = fgColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (countBadge != null && countBadge > 0) {
            Spacer(Modifier.width(7.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isFocused) KinoPalette.OnFocusSurface else KinoPalette.Brass)
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = countBadge.toString(),
                    style = KinoTheme.typography.techSpec.copy(
                        color = if (isFocused) KinoPalette.FocusSurface else KinoPalette.OnFocusSurface
                    )
                )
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
                    .background(if (badge.isAccent) KinoPalette.BrassWash else KinoPalette.Surface2.copy(alpha = 0.78f))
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
 * Full-bleed cinema backdrop with O(1) BlurHash ambient tint wash and multi-stop asymmetric scrim.
 * Keeps the right 55% of the artwork crisp while carving out a calm reading zone on the left & bottom.
 */
@Composable
fun KinoAmbientBackdrop(
    imageUrl: String,
    blurHash: String?,
    modifier: Modifier = Modifier
) {
    val targetAmbient = remember(blurHash) {
        Color(BlurHashDecoder.extractAmbientColorArgb(blurHash))
    }
    val animatedAmbient by animateColorAsState(
        targetValue = targetAmbient,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "ambient_wash"
    )

    Box(modifier = modifier.background(KinoPalette.Canvas)) {
        // Subtle hardware-free ambient wash from BlurHash DC color
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            animatedAmbient.copy(alpha = 0.24f),
                            KinoPalette.Canvas.copy(alpha = 0f)
                        ),
                        center = Offset(1150f, 180f),
                        radius = 1200f
                    )
                )
        )

        Crossfade(
            targetState = imageUrl,
            animationSpec = tween(durationMillis = 360),
            label = "backdrop_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { url ->
            if (url.isNotBlank()) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Left reading scrim (gentle 4-stop curve, never a harsh black bar)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to KinoPalette.Canvas.copy(alpha = 0.96f),
                        0.34f to KinoPalette.Canvas.copy(alpha = 0.78f),
                        0.62f to KinoPalette.Canvas.copy(alpha = 0.28f),
                        1.0f to KinoPalette.Canvas.copy(alpha = 0.14f)
                    )
                )
        )

        // Bottom floor scrim blending seamlessly into the Obsidian canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.45f to KinoPalette.Canvas.copy(alpha = 0.20f),
                        0.78f to KinoPalette.Canvas.copy(alpha = 0.86f),
                        1.0f to KinoPalette.Canvas
                    )
                )
        )
    }
}
