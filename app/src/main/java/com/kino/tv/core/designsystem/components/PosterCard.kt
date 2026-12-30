package com.kino.tv.core.designsystem.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.BlurHashDecoder
import com.kino.tv.core.domain.TicksConverter
import com.kino.tv.core.network.model.BaseItemDto

@Composable
fun rememberBlurHashBitmap(blurHash: String?, width: Int = 20, height: Int = 28): ImageBitmap? {
    return remember(blurHash, width, height) {
        val pixels = BlurHashDecoder.decodePixelsArgb(blurHash, width = width, height = height)
            ?: return@remember null
        Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
}

/**
 * Clean cinema artwork surface with instant BlurHash atmospheric backing and understated
 * Criterion-style editorial typography fallback when no remote poster is available.
 */
@Composable
fun KinoArtworkFrame(
    imageUrl: String,
    blurHash: String?,
    fallbackTitle: String,
    fallbackMeta: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val blurBitmap = rememberBlurHashBitmap(blurHash)
    val ambientTint = remember(blurHash) {
        Color(BlurHashDecoder.extractAmbientColorArgb(blurHash))
    }

    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ambientTint.copy(alpha = 0.42f),
                        KinoPalette.Surface1,
                        KinoPalette.Canvas
                    )
                )
            )
    ) {
        if (blurBitmap != null) {
            Image(
                bitmap = blurBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = fallbackTitle,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Refined Criterion-inspired typographic plate for Demo mode or missing server art
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.18f),
                                Color.Black.copy(alpha = 0.65f)
                            )
                        )
                    )
                    .padding(14.dp)
            ) {
                if (!fallbackMeta.isNullOrBlank()) {
                    Text(
                        text = fallbackMeta.uppercase(),
                        style = KinoTheme.typography.techSpec.copy(color = KinoPalette.Brass),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                }
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(2.dp)
                            .background(KinoPalette.Brass)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = fallbackTitle,
                        style = KinoTheme.typography.titleCard.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 19.sp
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Clean 2:3 Poster Card (Movies, Series, Books).
 * Artwork stays 100% uncluttered; title and year sit cleanly below and brighten on focus.
 */
@Composable
fun KinoPosterCard(
    item: BaseItemDto,
    imageUrl: String,
    onClick: () -> Unit,
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier,
    width: Dp = 152.dp
) {
    var isFocused by remember { mutableStateOf(false) }
    val titleColor by animateColorAsState(
        targetValue = if (isFocused) KinoPalette.InkPrimary else KinoPalette.InkPrimary.copy(alpha = 0.72f),
        animationSpec = tween(160),
        label = "poster_title_color"
    )
    val subtitle = buildList {
        item.productionYear?.let { add(it.toString()) }
        item.communityRating?.let { add("★ ${"%.1f".format(it)}") }
    }.joinToString("  ·  ")

    Column(
        modifier = modifier
            .width(width)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .cinemaFocusBezel(isFocused = isFocused, cornerRadius = KinoMetrics.CardCorner)
                .clip(RoundedCornerShape(KinoMetrics.CardCorner))
        ) {
            KinoArtworkFrame(
                imageUrl = imageUrl,
                blurHash = item.primaryBlurHash ?: item.backdropBlurHash,
                fallbackTitle = item.name,
                fallbackMeta = item.productionYear?.toString() ?: item.type,
                modifier = Modifier.fillMaxSize()
            )

            // Subtle unwatched episode counter (Series only)
            val unplayed = item.userData?.unplayedItemCount
            if (unplayed != null && unplayed > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(KinoPalette.Canvas.copy(alpha = 0.84f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = unplayed.toString(),
                        style = KinoTheme.typography.techSpec.copy(color = KinoPalette.InkPrimary)
                    )
                }
            } else if (item.userData?.played == true) {
                // Discreet brass watched hairline notch top-right
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .width(10.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(KinoPalette.Brass)
                )
            }

            // Hairline 3dp brass progress bar if resumable
            val progress = item.playedFraction
            if (progress > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(KinoPalette.Brass)
                    )
                }
            }
        }

        Spacer(Modifier.height(9.dp))

        Text(
            text = item.name,
            style = KinoTheme.typography.titleCard.copy(color = titleColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = KinoTheme.typography.metaLine.copy(
                    fontSize = 12.sp,
                    color = if (isFocused) KinoPalette.InkSecondary else KinoPalette.InkMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 16:9 Wide Card for Continue Watching, Next Up, Episodes, and Photos.
 */
@Composable
fun KinoWideCard(
    item: BaseItemDto,
    imageUrl: String,
    onClick: () -> Unit,
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier,
    width: Dp = 278.dp
) {
    var isFocused by remember { mutableStateOf(false) }
    val titleColor by animateColorAsState(
        targetValue = if (isFocused) KinoPalette.InkPrimary else KinoPalette.InkPrimary.copy(alpha = 0.78f),
        animationSpec = tween(160),
        label = "wide_title_color"
    )
    val primaryLabel = if (item.type == "Episode" && !item.seriesName.isNullOrBlank()) {
        item.seriesName
    } else {
        item.name
    }
    val secondaryLabel = when {
        item.type == "Episode" -> {
            val s = item.parentIndexNumber?.let { "S%02d".format(it) }.orEmpty()
            val e = item.indexNumber?.let { "E%02d".format(it) }.orEmpty()
            listOf("$s·$e".trim('·'), item.name).filter { it.isNotBlank() }.joinToString("  ")
        }
        item.type == "Photo" -> listOfNotNull(item.cameraModel, item.productionYear?.toString()).joinToString(" · ")
        else -> TicksConverter.formatRemaining(item.runTimeTicks, item.userData?.playbackPositionTicks)
            .ifBlank { TicksConverter.formatDuration(item.runTimeTicks) }
    }
    val remainingChip = TicksConverter.formatRemaining(item.runTimeTicks, item.userData?.playbackPositionTicks)

    Column(
        modifier = modifier
            .width(width)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .cinemaFocusBezel(isFocused = isFocused, cornerRadius = KinoMetrics.CardCorner)
                .clip(RoundedCornerShape(KinoMetrics.CardCorner))
        ) {
            KinoArtworkFrame(
                imageUrl = imageUrl,
                blurHash = item.backdropBlurHash ?: item.primaryBlurHash,
                fallbackTitle = primaryLabel,
                fallbackMeta = secondaryLabel,
                modifier = Modifier.fillMaxSize()
            )

            if (remainingChip.isNotBlank() && item.playedFraction > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 10.dp, end = 10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(KinoPalette.Canvas.copy(alpha = 0.82f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = remainingChip,
                        style = KinoTheme.typography.techSpec.copy(color = KinoPalette.InkPrimary)
                    )
                }
            }

            val progress = item.playedFraction
            if (progress > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(KinoPalette.Brass)
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = primaryLabel,
            style = KinoTheme.typography.titleCard.copy(color = titleColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (secondaryLabel.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = secondaryLabel,
                style = KinoTheme.typography.metaLine.copy(
                    fontSize = 12.sp,
                    color = if (isFocused) KinoPalette.InkSecondary else KinoPalette.InkMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 1:1 Vinyl Sleeve Card for Music Albums & Playlists.
 */
@Composable
fun KinoSquareCard(
    item: BaseItemDto,
    imageUrl: String,
    onClick: () -> Unit,
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier,
    size: Dp = 166.dp
) {
    var isFocused by remember { mutableStateOf(false) }
    val subtitle = item.albumArtist
        ?: item.artists.firstOrNull()
        ?: item.productionYear?.toString()
        ?: ""

    Column(
        modifier = modifier
            .width(size)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .cinemaFocusBezel(isFocused = isFocused, cornerRadius = KinoMetrics.CardCorner)
                .clip(RoundedCornerShape(KinoMetrics.CardCorner))
        ) {
            KinoArtworkFrame(
                imageUrl = imageUrl,
                blurHash = item.primaryBlurHash,
                fallbackTitle = item.name,
                fallbackMeta = subtitle,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.name,
            style = KinoTheme.typography.titleCard.copy(
                color = if (isFocused) KinoPalette.InkPrimary else KinoPalette.InkPrimary.copy(alpha = 0.78f)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = subtitle,
                    style = KinoTheme.typography.metaLine.copy(
                        fontSize = 12.sp,
                        color = if (isFocused) KinoPalette.InkSecondary else KinoPalette.InkMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
