package com.kino.tv.feature.player

import android.net.Uri
import android.view.KeyEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.data.PlayerSettings
import com.kino.tv.core.designsystem.components.KinoCircleIconButton
import com.kino.tv.core.designsystem.components.KinoFilterChip
import com.kino.tv.core.designsystem.components.KinoPillButton
import com.kino.tv.core.designsystem.components.TechBadgeRow
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.MediaFilterEngine
import com.kino.tv.core.domain.ResolvedPlayback
import com.kino.tv.core.domain.TicksConverter
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.core.network.model.MediaSegmentDto
import com.kino.tv.core.network.model.PlaybackProgressInfo
import com.kino.tv.core.network.model.PlaybackStartInfo
import com.kino.tv.core.network.model.PlaybackStopInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Cinema-Grade Android TV Video Player powered by Jetpack Media3 ExoPlayer.
 * - Full Jellyfin PlaybackInfo negotiation (Direct Play hardware first + seamless HLS fallback)
 * - Auto-hiding minimal OSD that never blocks the center frame
 * - Jellyfin 10.10+ MediaSegments ("Passer l'intro" / "Passer le générique")
 * - Non-intrusive side drawer for Audio tracks, Subtitles, Playback Speed, Transcode toggle & Stats HUD
 * - Live 10s Jellyfin progress reporting & remote media key support
 */
@OptIn(UnstableApi::class)
@Composable
fun CinemaPlayerScreen(
    session: KinoSession,
    repository: MediaRepository,
    playerSettings: PlayerSettings,
    itemId: String,
    initialAudioIndex: Int?,
    initialSubtitleIndex: Int?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var item by remember(itemId) { mutableStateOf<BaseItemDto?>(null) }
    var resolved by remember(itemId) { mutableStateOf<ResolvedPlayback?>(null) }
    var segments by remember(itemId) { mutableStateOf<List<MediaSegmentDto>>(emptyList()) }
    var loadError by remember(itemId) { mutableStateOf<String?>(null) }

    var selectedAudioIdx by remember(itemId) { mutableStateOf(initialAudioIndex) }
    var selectedSubIdx by remember(itemId) { mutableStateOf(initialSubtitleIndex) }
    var forceTranscode by remember(itemId) { mutableStateOf(false) }
    var playbackSpeed by remember(itemId) { mutableStateOf(1.0f) }

    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var showControls by remember { mutableStateOf(true) }
    var showTrackDrawer by remember { mutableStateOf(false) }
    var showStatsHud by remember { mutableStateOf(playerSettings.showTechHudByDefault) }
    var lastInteractionAt by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { rootFocus.requestFocus() }
    }
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(30_000L)
            .build()
    }

    fun pokeControls() {
        showControls = true
        lastInteractionAt = System.currentTimeMillis()
    }

    // Load item details, PlaybackInfo & MediaSegments
    LaunchedEffect(itemId, selectedAudioIdx, selectedSubIdx, forceTranscode) {
        loadError = null
        runCatching {
            val detail = item ?: repository.loadItemDetail(session, itemId).item.also { item = it }
            val playback = repository.resolvePlayback(
                session = session,
                item = detail,
                settings = playerSettings,
                preferredAudioIndex = selectedAudioIdx,
                preferredSubtitleIndex = selectedSubIdx,
                forceTranscode = forceTranscode
            ) ?: error("Aucune source lisible fournie par Jellyfin.")
            val segs = repository.getMediaSegments(session, itemId)
            Triple(detail, playback, segs)
        }.onSuccess { (detail, playback, segs) ->
            resolved = playback
            segments = segs

            val subConfigs = playback.externalSubtitles.map { sub ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                    .setMimeType(sub.mimeType)
                    .setLanguage(sub.language)
                    .setLabel(sub.label)
                    .setSelectionFlags(if (sub.isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }
            val mediaItem = MediaItem.Builder()
                .setUri(playback.streamUrl)
                .setSubtitleConfigurations(subConfigs)
                .build()

            val resumeAt = if (positionMs > 0L) positionMs else playback.startPositionMs
            val chosenAudioStream = playback.audioTracks.firstOrNull { it.index == selectedAudioIdx }
            val chosenSubStream = playback.subtitleTracks.firstOrNull { it.index == selectedSubIdx }
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, selectedSubIdx == null)
                .apply {
                    chosenAudioStream?.language?.takeIf { it.isNotBlank() }?.let { setPreferredAudioLanguage(it) }
                    chosenSubStream?.language?.takeIf { it.isNotBlank() }?.let { setPreferredTextLanguage(it) }
                }
                .build()

            exoPlayer.setMediaItem(mediaItem, resumeAt)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            exoPlayer.setPlaybackSpeed(playbackSpeed)

            repository.reportStart(
                session,
                PlaybackStartInfo(
                    itemId = detail.id,
                    mediaSourceId = playback.mediaSourceId,
                    playSessionId = playback.playSessionId,
                    playMethod = playback.playMethod.apiValue,
                    positionTicks = TicksConverter.msToTicks(resumeAt),
                    audioStreamIndex = playback.selectedAudioIndex,
                    subtitleStreamIndex = playback.selectedSubtitleIndex
                )
            )
        }.onFailure { err ->
            loadError = err.message ?: "Erreur lors du démarrage de la lecture."
        }
    }

    // Attach ExoPlayer listener & release cleanly with Jellyfin PlaybackStopped report
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) pokeControls()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val stopPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val snapItem = item
            val snapResolved = resolved
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            if (snapItem != null && snapResolved != null) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    repository.reportStop(
                        session,
                        PlaybackStopInfo(
                            itemId = snapItem.id,
                            mediaSourceId = snapResolved.mediaSourceId,
                            playSessionId = snapResolved.playSessionId,
                            positionTicks = TicksConverter.msToTicks(stopPos)
                        )
                    )
                }
            }
        }
    }

    // 500ms UI clock tick + 10s Jellyfin Progress sync + auto-hide OSD after 4s
    LaunchedEffect(exoPlayer, resolved) {
        var tickCounter = 0
        while (isActive) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)

            // Auto-hide OSD during active playback
            if (showControls && !showTrackDrawer && isPlaying &&
                System.currentTimeMillis() - lastInteractionAt > 4_000L
            ) {
                showControls = false
            }

            // Auto-skip Intro segment if user enabled it in Settings
            if (playerSettings.autoSkipIntro && segments.isNotEmpty()) {
                val activeIntro = segments.firstOrNull { seg ->
                    seg.type.equals("Intro", true) &&
                        positionMs in TicksConverter.ticksToMs(seg.startTicks)..TicksConverter.ticksToMs(seg.endTicks)
                }
                if (activeIntro != null) {
                    exoPlayer.seekTo(TicksConverter.ticksToMs(activeIntro.endTicks))
                }
            }

            tickCounter++
            if (tickCounter % 20 == 0) {
                val curItem = item
                val curResolved = resolved
                if (curItem != null && curResolved != null) {
                    repository.reportProgress(
                        session,
                        PlaybackProgressInfo(
                            itemId = curItem.id,
                            mediaSourceId = curResolved.mediaSourceId,
                            playSessionId = curResolved.playSessionId,
                            playMethod = curResolved.playMethod.apiValue,
                            positionTicks = TicksConverter.msToTicks(positionMs),
                            isPaused = !isPlaying,
                            audioStreamIndex = curResolved.selectedAudioIndex,
                            subtitleStreamIndex = curResolved.selectedSubtitleIndex
                        )
                    )
                }
            }
            delay(500L)
        }
    }

    val activeSegment = remember(positionMs, segments) {
        segments.firstOrNull { seg ->
            val start = TicksConverter.ticksToMs(seg.startTicks)
            val end = TicksConverter.ticksToMs(seg.endTicks)
            positionMs in start..end && (end - start) > 2_000L
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        pokeControls()
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        exoPlayer.seekForward()
                        pokeControls()
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        exoPlayer.seekBack()
                        pokeControls()
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!showControls && !showTrackDrawer) {
                            exoPlayer.seekForward()
                            pokeControls()
                            true
                        } else {
                            lastInteractionAt = System.currentTimeMillis()
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!showControls && !showTrackDrawer) {
                            exoPlayer.seekBack()
                            pokeControls()
                            true
                        } else {
                            lastInteractionAt = System.currentTimeMillis()
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (!showControls) {
                            pokeControls()
                            true
                        } else {
                            lastInteractionAt = System.currentTimeMillis()
                            false
                        }
                    }
                    KeyEvent.KEYCODE_MENU -> {
                        showTrackDrawer = !showTrackDrawer
                        pokeControls()
                        true
                    }
                    KeyEvent.KEYCODE_BACK -> {
                        when {
                            showTrackDrawer -> {
                                showTrackDrawer = false
                                true
                            }
                            showControls -> {
                                showControls = false
                                true
                            }
                            else -> {
                                onBack()
                                true
                            }
                        }
                    }
                    else -> {
                        lastInteractionAt = System.currentTimeMillis()
                        false
                    }
                }
            }
            .focusable()
    ) {
        // Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    keepScreenOn = true
                    subtitleView?.setFractionalTextSize(
                        androidx.media3.ui.SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * playerSettings.subtitleTextScale
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Error overlay if playback failed
        if (loadError != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas.copy(alpha = 0.92f))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "Lecture impossible", style = KinoTheme.typography.displayScreen)
                    Spacer(Modifier.height(8.dp))
                    Text(text = loadError!!, style = KinoTheme.typography.bodyOverview)
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KinoPillButton(
                            label = "Forcer le transcodage HLS",
                            emphasized = true,
                            onClick = { forceTranscode = true }
                        )
                        KinoPillButton(label = "Retour", onClick = onBack)
                    }
                }
            }
        }

        // Floating Skip Intro / Credits pill (appears cleanly bottom-right above scrubber)
        AnimatedVisibility(
            visible = activeSegment != null && !showTrackDrawer,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 52.dp, bottom = if (showControls) 142.dp else 44.dp)
        ) {
            activeSegment?.let { seg ->
                val label = when {
                    seg.type.equals("Intro", true) -> "Passer l'intro"
                    seg.type.equals("Recap", true) -> "Passer le résumé"
                    seg.type.equals("Outro", true) -> "Passer le générique"
                    else -> "Passer le segment"
                }
                KinoPillButton(
                    label = label,
                    icon = Icons.Rounded.SkipNext,
                    emphasized = true,
                    onClick = { exoPlayer.seekTo(TicksConverter.ticksToMs(seg.endTicks)) }
                )
            }
        }

        // Technical "Stats for Nerds" HUD (top-right, restrained monospace)
        if (showStatsHud && resolved != null) {
            val r = resolved!!
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 28.dp, end = 44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(KinoPalette.Canvas.copy(alpha = 0.82f))
                    .border(1.dp, KinoPalette.Hairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(text = "STATS FOR NERDS", style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass))
                Text(text = "Mode : ${r.playMethod.displayLabel}", style = KinoTheme.typography.techSpec)
                Text(text = "Conteneur : ${(r.container ?: "auto").uppercase()} · HLS=${r.isHls}", style = KinoTheme.typography.techSpec)
                r.bitrate?.let { bps ->
                    Text(text = "Débit : ${"%.1f".format(bps / 1_000_000.0)} Mbps", style = KinoTheme.typography.techSpec)
                }
                Text(text = "Vitesse : ${playbackSpeed}x", style = KinoTheme.typography.techSpec)
            }
        }

        // Minimal Cinema OSD (top title fade + bottom scrubber & crisp controls — never blocks center!)
        AnimatedVisibility(
            visible = showControls && loadError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top cinema title bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .background(
                            Brush.verticalGradient(
                                listOf(KinoPalette.Canvas.copy(alpha = 0.84f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 48.dp, vertical = 28.dp)
                ) {
                    KinoCircleIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Quitter",
                        onClick = onBack
                    )
                    Column {
                        item?.seriesName?.takeIf { it.isNotBlank() }?.let { series ->
                            Text(
                                text = series.uppercase(),
                                style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass)
                            )
                        }
                        Text(
                            text = item?.name.orEmpty(),
                            style = KinoTheme.typography.headlineSection
                        )
                        item?.let {
                            Spacer(Modifier.height(4.dp))
                            TechBadgeRow(badges = MediaFilterEngine.extractTechSpecs(it))
                        }
                    }
                }

                // Bottom Cinema Scrubber + Transport Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, KinoPalette.Canvas.copy(alpha = 0.92f))
                            )
                        )
                        .padding(horizontal = 48.dp, vertical = 28.dp)
                ) {
                    // Time stamps + Hairline Brass Scrubber with Chapter Marks
                    val fraction = if (durationMs > 0L) {
                        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = TicksConverter.formatClockMs(positionMs),
                            style = KinoTheme.typography.techSpec.copy(fontSize = 13.sp)
                        )
                        Text(
                            text = "-${TicksConverter.formatClockMs((durationMs - positionMs).coerceAtLeast(0L))}",
                            style = KinoTheme.typography.techSpec.copy(
                                fontSize = 13.sp,
                                color = KinoPalette.InkSecondary
                            )
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(KinoPalette.Surface3)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .fillMaxHeight()
                                .background(KinoPalette.Brass)
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KinoCircleIconButton(
                                icon = Icons.Rounded.FastRewind,
                                contentDescription = "-10s",
                                onClick = { exoPlayer.seekBack(); pokeControls() }
                            )
                            KinoCircleIconButton(
                                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Lecture",
                                active = true,
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    pokeControls()
                                }
                            )
                            KinoCircleIconButton(
                                icon = Icons.Rounded.FastForward,
                                contentDescription = "+30s",
                                onClick = { exoPlayer.seekForward(); pokeControls() }
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KinoFilterChip(
                                label = "Pistes & Sous-titres",
                                selected = showTrackDrawer,
                                leadingIcon = Icons.Rounded.Subtitles,
                                onClick = { showTrackDrawer = !showTrackDrawer; pokeControls() }
                            )
                            KinoFilterChip(
                                label = "${playbackSpeed}x",
                                selected = playbackSpeed != 1.0f,
                                leadingIcon = Icons.Rounded.Speed,
                                onClick = {
                                    val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
                                    playbackSpeed = speeds[(speeds.indexOf(playbackSpeed) + 1) % speeds.size]
                                    exoPlayer.setPlaybackSpeed(playbackSpeed)
                                    pokeControls()
                                }
                            )
                            KinoFilterChip(
                                label = "Stats",
                                selected = showStatsHud,
                                leadingIcon = Icons.Rounded.Info,
                                onClick = { showStatsHud = !showStatsHud; pokeControls() }
                            )
                        }
                    }
                }
            }
        }

        // Slide-over Audio / Subtitle / Quality Drawer (never covers left video preview!)
        AnimatedVisibility(
            visible = showTrackDrawer,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            val r = resolved
            Column(
                modifier = Modifier
                    .width(340.dp)
                    .fillMaxHeight()
                    .background(KinoPalette.Surface1.copy(alpha = 0.96f))
                    .border(1.dp, KinoPalette.HairlineSubtle)
                    .padding(24.dp)
            ) {
                Text(text = "FLUX & PISTES", style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass))
                Spacer(Modifier.height(4.dp))
                Text(text = "Réglages de lecture", style = KinoTheme.typography.headlineSection)
                Spacer(Modifier.height(18.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (r != null && r.audioTracks.isNotEmpty()) {
                        item {
                            Text(text = "PISTE AUDIO", style = KinoTheme.typography.eyebrow)
                        }
                        r.audioTracks.forEach { track ->
                            item(key = "aud_${track.index}") {
                                KinoFilterChip(
                                    label = track.displayTitle ?: track.language?.uppercase() ?: "Audio #${track.index}",
                                    selected = selectedAudioIdx == track.index,
                                    leadingIcon = Icons.Rounded.GraphicEq,
                                    onClick = { selectedAudioIdx = track.index }
                                )
                            }
                        }
                    }

                    if (r != null && r.subtitleTracks.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(6.dp))
                            Text(text = "SOUS-TITRES", style = KinoTheme.typography.eyebrow)
                        }
                        item(key = "sub_off") {
                            KinoFilterChip(
                                label = "Désactivés",
                                selected = selectedSubIdx == null,
                                onClick = { selectedSubIdx = null }
                            )
                        }
                        r.subtitleTracks.forEach { sub ->
                            item(key = "sub_${sub.index}") {
                                KinoFilterChip(
                                    label = sub.displayTitle ?: sub.language?.uppercase() ?: "Sous-titre #${sub.index}",
                                    selected = selectedSubIdx == sub.index,
                                    leadingIcon = Icons.Rounded.Subtitles,
                                    onClick = { selectedSubIdx = sub.index }
                                )
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(text = "MOTEUR DE STREAMING", style = KinoTheme.typography.eyebrow)
                        Spacer(Modifier.height(8.dp))
                        KinoFilterChip(
                            label = if (forceTranscode) "Transcodage HLS forcé" else "Auto (Direct Play prioritaire)",
                            selected = forceTranscode,
                            onClick = { forceTranscode = !forceTranscode }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                KinoPillButton(
                    label = "Fermer le tiroir",
                    emphasized = true,
                    onClick = { showTrackDrawer = false },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
