package com.kino.tv.feature.music

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.tv.material3.Text
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.designsystem.components.KinoAmbientBackdrop
import com.kino.tv.core.designsystem.components.KinoArtworkFrame
import com.kino.tv.core.designsystem.components.KinoCircleIconButton
import com.kino.tv.core.designsystem.components.KinoFilterChip
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.TicksConverter
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.core.network.model.LyricLineDto
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive

data class MusicPlaybackState(
    val queue: List<BaseItemDto> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val shuffleEnabled: Boolean = false
) {
    val currentTrack: BaseItemDto?
        get() = queue.getOrNull(currentIndex)
}

/**
 * Persistent background audio queue manager backed by Media3 ExoPlayer.
 * Enables seamless listening while browsing Movies, Photos, or Books in Kino.
 */
class MusicPlayerController(
    context: Context,
    private val repository: MediaRepository
) {
    private val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()
    private val _state = MutableStateFlow(MusicPlaybackState())
    val state: StateFlow<MusicPlaybackState> = _state.asStateFlow()

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.value = _state.value.copy(isPlaying = isPlaying)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = player.currentMediaItemIndex
                if (idx in _state.value.queue.indices) {
                    _state.value = _state.value.copy(currentIndex = idx)
                }
            }
        })
    }

    fun playQueue(session: KinoSession, tracks: List<BaseItemDto>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeStart = startIndex.coerceIn(0, tracks.lastIndex)
        _state.value = MusicPlaybackState(
            queue = tracks,
            currentIndex = safeStart,
            isPlaying = true,
            shuffleEnabled = player.shuffleModeEnabled
        )

        if (!session.isDemo) {
            val mediaItems = tracks.map { track ->
                MediaItem.fromUri(repository.apiClient.directAudioUrl(session, track.id))
            }
            player.setMediaItems(mediaItems, safeStart, 0L)
            player.prepare()
            player.playWhenReady = true
        }
    }

    fun togglePlayPause() {
        val cur = _state.value
        if (player.mediaItemCount > 0) {
            if (player.isPlaying) player.pause() else player.play()
        } else {
            _state.value = cur.copy(isPlaying = !cur.isPlaying)
        }
    }

    fun skipNext() {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        val next = (cur.currentIndex + 1) % cur.queue.size
        jumpTo(next)
    }

    fun skipPrevious() {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        val prev = if (cur.currentIndex > 0) cur.currentIndex - 1 else cur.queue.lastIndex
        jumpTo(prev)
    }

    fun jumpTo(index: Int) {
        val cur = _state.value
        if (index !in cur.queue.indices) return
        _state.value = cur.copy(currentIndex = index, isPlaying = true)
        if (player.mediaItemCount > index) {
            player.seekToDefaultPosition(index)
            player.playWhenReady = true
        }
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        player.shuffleModeEnabled = next
        _state.value = _state.value.copy(shuffleEnabled = next)
    }

    fun currentPositionMs(): Long = player.currentPosition.coerceAtLeast(0L)
    fun currentDurationMs(): Long = player.duration.coerceAtLeast(0L)

    fun release() {
        player.release()
    }
}

/**
 * Editorial 10-Foot Music Now-Playing stage:
 * Left: Crisp 1:1 album cover + track metadata + minimalist transport bar.
 * Right: Live synced Jellyfin lyrics OR focusable Queue panel.
 */
@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
fun MusicNowPlayingScreen(
    session: KinoSession,
    repository: MediaRepository,
    controller: MusicPlayerController,
    onBack: () -> Unit
) {
    val state by controller.state.collectAsState()
    val track = state.currentTrack
    var showLyrics by remember { mutableStateOf(true) }
    var lyrics by remember(track?.id) { mutableStateOf<List<LyricLineDto>>(emptyList()) }
    var posMs by remember(track?.id) { mutableLongStateOf(0L) }
    var durMs by remember(track?.id) { mutableLongStateOf(TicksConverter.ticksToMs(track?.runTimeTicks)) }

    LaunchedEffect(track?.id) {
        if (track != null) {
            durMs = TicksConverter.ticksToMs(track.runTimeTicks)
            lyrics = runCatching { repository.getLyrics(session, track.id)?.lyrics }.getOrNull().orEmpty()
        }
    }

    LaunchedEffect(state.isPlaying, track?.id) {
        while (isActive) {
            if (session.isDemo) {
                if (state.isPlaying && durMs > 0L) {
                    posMs = (posMs + 500L) % durMs
                }
            } else {
                posMs = controller.currentPositionMs()
                val liveDur = controller.currentDurationMs()
                if (liveDur > 0L) durMs = liveDur
            }
            delay(500L)
        }
    }

    val coverItemId = track?.albumId ?: track?.id.orEmpty()
    val coverUrl = if (coverItemId.isNotBlank() && !session.isDemo) {
        repository.apiClient.imageUrl(session, coverItemId, "Primary", maxWidth = 800)
    } else ""

    Box(modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)) {
        KinoAmbientBackdrop(
            imageUrl = coverUrl,
            blurHash = track?.primaryBlurHash,
            modifier = Modifier.fillMaxSize()
        )

        if (track == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(text = "Aucune piste en cours de lecture.", style = KinoTheme.typography.headlineSection)
            }
            return
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = KinoMetrics.HorizontalMargin, vertical = 38.dp),
            horizontalArrangement = Arrangement.spacedBy(54.dp)
        ) {
            // Left: Vinyl Cover + Transport
            Column(
                modifier = Modifier.weight(0.45f).fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                KinoCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Retour",
                    onClick = onBack
                )

                Column {
                    Box(
                        modifier = Modifier
                            .width(288.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, KinoPalette.Hairline, RoundedCornerShape(10.dp))
                    ) {
                        KinoArtworkFrame(
                            imageUrl = coverUrl,
                            blurHash = track.primaryBlurHash,
                            fallbackTitle = track.album ?: track.name,
                            fallbackMeta = track.albumArtist ?: track.artists.firstOrNull(),
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(Modifier.height(22.dp))
                    Text(
                        text = track.name,
                        style = KinoTheme.typography.displayScreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = listOfNotNull(
                            track.artists.joinToString(", ").ifBlank { track.albumArtist },
                            track.album
                        ).joinToString("  ·  "),
                        style = KinoTheme.typography.bodyOverview,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(18.dp))

                    val progress = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(KinoPalette.Surface3)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .background(KinoPalette.Brass)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(text = TicksConverter.formatClockMs(posMs), style = KinoTheme.typography.techSpec)
                        Text(
                            text = TicksConverter.formatClockMs(durMs),
                            style = KinoTheme.typography.techSpec.copy(color = KinoPalette.InkMuted)
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        KinoCircleIconButton(Icons.Rounded.SkipPrevious, "Précédent", onClick = controller::skipPrevious)
                        KinoCircleIconButton(
                            icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Lecture/Pause",
                            active = true,
                            onClick = controller::togglePlayPause
                        )
                        KinoCircleIconButton(Icons.Rounded.SkipNext, "Suivant", onClick = controller::skipNext)
                        KinoCircleIconButton(
                            icon = Icons.Rounded.Shuffle,
                            contentDescription = "Aléatoire",
                            active = state.shuffleEnabled,
                            onClick = controller::toggleShuffle
                        )
                    }
                }
            }

            // Right: Synced Lyrics or Focusable Queue
            Column(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KinoFilterChip(
                        label = "Paroles",
                        selected = showLyrics,
                        leadingIcon = Icons.Rounded.Lyrics,
                        onClick = { showLyrics = true }
                    )
                    KinoFilterChip(
                        label = "File d'attente (${state.queue.size})",
                        selected = !showLyrics,
                        leadingIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                        onClick = { showLyrics = false }
                    )
                }

                Spacer(Modifier.height(22.dp))

                if (showLyrics) {
                    if (lyrics.isEmpty()) {
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = "Aucune parole synchronisée disponible pour ce titre.",
                                style = KinoTheme.typography.bodyOverview
                            )
                        }
                    } else {
                        val activeLineIdx = lyrics.indexOfLast { line ->
                            val start = line.startTicks?.let { TicksConverter.ticksToMs(it) } ?: Long.MAX_VALUE
                            start <= posMs
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(lyrics) { idx, line ->
                                val isCurrent = idx == activeLineIdx
                                Text(
                                    text = line.text,
                                    style = KinoTheme.typography.headlineSection.copy(
                                        fontSize = if (isCurrent) 24.sp else 19.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                        lineHeight = if (isCurrent) 31.sp else 25.sp,
                                        color = if (isCurrent) KinoPalette.InkPrimary else KinoPalette.InkMuted
                                    )
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(state.queue, key = { idx, t -> "${idx}_${t.id}" }) { idx, qTrack ->
                            val current = idx == state.currentIndex
                            com.kino.tv.core.designsystem.components.KinoTvSurface(
                                onClick = { controller.jumpTo(idx) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                containerColor = if (current) KinoPalette.BrassWash else KinoPalette.Surface1.copy(alpha = 0.78f),
                                focusedContainerColor = KinoPalette.FocusSurface,
                                contentColor = KinoPalette.InkPrimary,
                                focusedContentColor = KinoPalette.OnFocusSurface,
                                borderColor = if (current) KinoPalette.BrassBorder else androidx.compose.ui.graphics.Color.Transparent,
                                focusedBorderColor = KinoPalette.FocusSurface,
                                borderWidth = 1.dp,
                                focusedBorderWidth = 2.dp,
                                focusedScale = 1.015f
                            ) {
                                val fg = androidx.tv.material3.LocalContentColor.current
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = "%02d".format(idx + 1),
                                        style = KinoTheme.typography.techSpec.copy(
                                            color = if (fg == KinoPalette.OnFocusSurface) fg else if (current) KinoPalette.Brass else KinoPalette.InkMuted
                                        ),
                                        modifier = Modifier.width(34.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = qTrack.name,
                                            style = KinoTheme.typography.titleCard.copy(color = fg),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = qTrack.artists.joinToString(", ").ifBlank { qTrack.albumArtist.orEmpty() },
                                            style = KinoTheme.typography.metaLine.copy(
                                                fontSize = 12.sp,
                                                color = fg.copy(alpha = 0.72f)
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = TicksConverter.formatClockMs(TicksConverter.ticksToMs(qTrack.runTimeTicks)),
                                        style = KinoTheme.typography.techSpec.copy(color = fg.copy(alpha = 0.85f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
