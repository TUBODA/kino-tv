package com.kino.tv.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.BlurHashDecoder
import com.kino.tv.core.domain.TicksConverter
import com.kino.tv.core.network.model.BaseItemDto

/**
 * Zero-jank cinema artwork surface:
 * - O(1) BlurHash DC color tint (zero Bitmap/cos/pow loop on main thread!)
 * - Exact Coil decode dimensions to prevent decoding 2000px posters into Fire TV RAM
 * - Zero crossfade alpha double-draw on fast-scrolling card grids
 */
@Composable
fun KinoArtworkFrame(
    imageUrl: String,
    blurHash: String?,
    fallbackTitle: String,
    fallbackMeta: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    decodeWidthPx: Int = 300,
    decodeHeightPx: Int = 450
) {
    val context = LocalContext.current
    val ambientTint = remember(blurHash) {
        val raw = BlurHashDecoder.extractAmbientColorArgb(blurHash)
        Color(raw).copy(alpha = 0.28f)
    }
    val imageRequest = remember(imageUrl, decodeWidthPx, decodeHeightPx) {
        if (imageUrl.isBlank()) null else {
            ImageRequest.Builder(context)
                .data(imageUrl)
                .size(decodeWidthPx, decodeHeightPx)
                .crossfade(false)
                .build()
        }
    }

    Box(modifier = modifier.background(KinoPalette.Surface1)) {
        // Ultra-cheap O(1) tinted base behind artwork
        Box(modifier = Modifier.fillMaxSize().background(ambientTint))

        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = fallbackTitle,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KinoPalette.Canvas.copy(alpha = 0.45f))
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
 * Clean 2:3 Poster Card using a single native TV `Surface` focus target with inset double-bezel.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KinoPosterCard(
    item: BaseItemDto,
    imageUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    width: Dp = 148.dp
) {
    var isFocused by remember { mutableStateOf(false) }
    val subtitle = remember(item.productionYear, item.communityRating) {
        buildList {
            item.productionYear?.let { add(it.toString()) }
            item.communityRating?.let { add("★ ${"%.1f".format(it)}") }
        }.joinToString("  ·  ")
    }
    val cardShape = RoundedCornerShape(KinoMetrics.CardCorner)

    Column(modifier = modifier.width(width)) {
        Surface(
            onClick = onClick,
            shape = ClickableSurfaceDefaults.shape(shape = cardShape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.045f),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = KinoPalette.Surface1,
                focusedContainerColor = KinoPalette.Surface1
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(2.5.dp, KinoPalette.FocusSurface),
                    inset = 2.dp,
                    shape = cardShape
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocused()
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                KinoArtworkFrame(
                    imageUrl = imageUrl,
                    blurHash = item.primaryBlurHash ?: item.backdropBlurHash,
                    fallbackTitle = item.name,
                    fallbackMeta = item.productionYear?.toString() ?: item.type,
                    decodeWidthPx = 280,
                    decodeHeightPx = 420,
                    modifier = Modifier.fillMaxSize()
                )

                val unplayed = item.userData?.unplayedItemCount
                if (unplayed != null && unplayed > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(KinoPalette.Canvas.copy(alpha = 0.86f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = unplayed.toString(),
                            style = KinoTheme.typography.techSpec.copy(color = KinoPalette.InkPrimary)
                        )
                    }
                } else if (item.userData?.played == true) {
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
        }

        Spacer(Modifier.height(9.dp))

        Text(
            text = item.name,
            style = KinoTheme.typography.titleCard.copy(
                color = if (isFocused) KinoPalette.InkPrimary else KinoPalette.InkPrimary.copy(alpha = 0.72f)
            ),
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
 * 16:9 Wide Card using a single native TV `Surface` focus target.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KinoWideCard(
    item: BaseItemDto,
    imageUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    width: Dp = 272.dp
) {
    var isFocused by remember { mutableStateOf(false) }
    val primaryLabel = remember(item.type, item.seriesName, item.name) {
        if (item.type == "Episode" && !item.seriesName.isNullOrBlank()) item.seriesName else item.name
    }
    val secondaryLabel = remember(item.id, item.userData?.playbackPositionTicks) {
        when {
            item.type == "Episode" -> {
                val s = item.parentIndexNumber?.let { "S%02d".format(it) }.orEmpty()
                val e = item.indexNumber?.let { "E%02d".format(it) }.orEmpty()
                listOf("$s·$e".trim('·'), item.name).filter { it.isNotBlank() }.joinToString("  ")
            }
            item.type == "Photo" -> listOfNotNull(item.cameraModel, item.productionYear?.toString()).joinToString(" · ")
            else -> TicksConverter.formatRemaining(item.runTimeTicks, item.userData?.playbackPositionTicks)
                .ifBlank { TicksConverter.formatDuration(item.runTimeTicks) }
        }
    }
    val remainingChip = remember(item.runTimeTicks, item.userData?.playbackPositionTicks) {
        TicksConverter.formatRemaining(item.runTimeTicks, item.userData?.playbackPositionTicks)
    }
    val cardShape = RoundedCornerShape(KinoMetrics.CardCorner)

    Column(modifier = modifier.width(width)) {
        Surface(
            onClick = onClick,
            shape = ClickableSurfaceDefaults.shape(shape = cardShape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = KinoPalette.Surface1,
                focusedContainerColor = KinoPalette.Surface1
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(2.5.dp, KinoPalette.FocusSurface),
                    inset = 2.dp,
                    shape = cardShape
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocused()
                }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                KinoArtworkFrame(
                    imageUrl = imageUrl,
                    blurHash = item.backdropBlurHash ?: item.primaryBlurHash,
                    fallbackTitle = primaryLabel,
                    fallbackMeta = secondaryLabel,
                    decodeWidthPx = 480,
                    decodeHeightPx = 270,
                    modifier = Modifier.fillMaxSize()
                )

                if (remainingChip.isNotBlank() && item.playedFraction > 0.01f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = 10.dp, end = 10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(KinoPalette.Canvas.copy(alpha = 0.84f))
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
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = primaryLabel,
            style = KinoTheme.typography.titleCard.copy(
                color = if (isFocused) KinoPalette.InkPrimary else KinoPalette.InkPrimary.copy(alpha = 0.78f)
            ),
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
 * 1:1 Vinyl Sleeve Card using a single native TV `Surface` focus target.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KinoSquareCard(
    item: BaseItemDto,
    imageUrl: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    size: Dp = 162.dp
) {
    var isFocused by remember { mutableStateOf(false) }
    val subtitle = remember(item.albumArtist, item.artists, item.productionYear) {
        item.albumArtist ?: item.artists.firstOrNull() ?: item.productionYear?.toString() ?: ""
    }
    val cardShape = RoundedCornerShape(KinoMetrics.CardCorner)

    Column(modifier = modifier.width(size)) {
        Surface(
            onClick = onClick,
            shape = ClickableSurfaceDefaults.shape(shape = cardShape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.045f),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = KinoPalette.Surface1,
                focusedContainerColor = KinoPalette.Surface1
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(
                    border = BorderStroke(2.5.dp, KinoPalette.FocusSurface),
                    inset = 2.dp,
                    shape = cardShape
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocused()
                }
        ) {
            KinoArtworkFrame(
                imageUrl = imageUrl,
                blurHash = item.primaryBlurHash,
                fallbackTitle = item.name,
                fallbackMeta = subtitle,
                decodeWidthPx = 320,
                decodeHeightPx = 320,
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
