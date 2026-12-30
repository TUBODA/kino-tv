package com.kino.tv.feature.photos

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.designsystem.components.KinoArtworkFrame
import com.kino.tv.core.designsystem.components.KinoCircleIconButton
import com.kino.tv.core.designsystem.components.KinoFilterChip
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import kotlinx.coroutines.delay

/**
 * Full-bleed 10-foot Photo Lightbox with subtle Ken Burns slideshow and toggleable EXIF overlay.
 * D-pad Left/Right flips photos, Center toggles slideshow, Up toggles EXIF metadata.
 */
@Composable
fun PhotoLightboxScreen(
    session: KinoSession,
    repository: MediaRepository,
    photos: List<BaseItemDto>,
    initialIndex: Int,
    onBack: () -> Unit
) {
    if (photos.isEmpty()) {
        onBack()
        return
    }
    var currentIndex by remember(initialIndex) { mutableIntStateOf(initialIndex.coerceIn(0, photos.lastIndex)) }
    var slideshowPlaying by remember { mutableStateOf(false) }
    var showOverlay by remember { mutableStateOf(true) }

    LaunchedEffect(slideshowPlaying, currentIndex) {
        if (slideshowPlaying && photos.size > 1) {
            delay(6_000L)
            currentIndex = (currentIndex + 1) % photos.size
        }
    }

    val kenBurns = rememberInfiniteTransition(label = "ken_burns")
    val slowScale by kenBurns.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ken_burns_scale"
    )

    val photo = photos[currentIndex]
    val rootFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { rootFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        currentIndex = (currentIndex + 1) % photos.size
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        currentIndex = if (currentIndex > 0) currentIndex - 1 else photos.lastIndex
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        showOverlay = !showOverlay
                        true
                    }
                    KeyEvent.KEYCODE_BACK -> {
                        onBack()
                        true
                    }
                    else -> false
                }
            }
            .focusable()
    ) {
        Crossfade(
            targetState = photo,
            animationSpec = tween(420),
            label = "photo_fade",
            modifier = Modifier.fillMaxSize()
        ) { current ->
            val url = repository.resolveImageUrl(session, current, "Primary", 1920)
            KinoArtworkFrame(
                imageUrl = url,
                blurHash = current.primaryBlurHash,
                fallbackTitle = current.name,
                fallbackMeta = listOfNotNull(current.cameraMake, current.cameraModel).joinToString(" "),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = if (slideshowPlaying) slowScale else 1f
                        scaleX = s
                        scaleY = s
                    }
            )
        }

        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(KinoPalette.Canvas.copy(alpha = 0.78f), Color.Transparent)))
                        .padding(horizontal = 44.dp, vertical = 26.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        KinoCircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Fermer", onClick = onBack)
                        Column {
                            Text(text = photo.name, style = KinoTheme.typography.headlineSection)
                            Text(
                                text = "${currentIndex + 1} / ${photos.size}",
                                style = KinoTheme.typography.techSpec.copy(color = KinoPalette.Brass)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KinoFilterChip(
                            label = if (slideshowPlaying) "Diaporama actif" else "Diaporama",
                            selected = slideshowPlaying,
                            leadingIcon = if (slideshowPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            onClick = { slideshowPlaying = !slideshowPlaying }
                        )
                        KinoFilterChip(
                            label = "Masquer infos",
                            selected = false,
                            leadingIcon = Icons.Rounded.Info,
                            onClick = { showOverlay = false }
                        )
                    }
                }

                // Bottom EXIF Bar
                val exifLine = buildList {
                    listOfNotNull(photo.cameraMake, photo.cameraModel).joinToString(" ")
                        .takeIf { it.isNotBlank() }?.let { add(it) }
                    photo.aperture?.let { add("f/${"%.1f".format(it)}") }
                    photo.isoSpeedRating?.let { add("ISO $it") }
                    if (photo.width != null && photo.height != null) add("${photo.width}×${photo.height}")
                    photo.premiereDate?.take(10)?.let { add(it) }
                }.joinToString("   ·   ")

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, KinoPalette.Canvas.copy(alpha = 0.88f))))
                        .padding(horizontal = 48.dp, vertical = 26.dp)
                ) {
                    if (!photo.overview.isNullOrBlank()) {
                        Text(text = photo.overview, style = KinoTheme.typography.bodyOverview)
                        Spacer(Modifier.height(6.dp))
                    }
                    if (exifLine.isNotBlank()) {
                        Text(text = exifLine, style = KinoTheme.typography.techSpec.copy(color = KinoPalette.InkSecondary))
                    }
                }
            }
        }
    }
}
