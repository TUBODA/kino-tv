package com.kino.tv.feature.livetv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.tv.material3.Text
import com.kino.tv.core.data.LiveTvGuideData
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.designsystem.components.KinoPillButton
import com.kino.tv.core.designsystem.components.KinoWideCard
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Clean 10-foot Jellyfin Live TV & Horizontal EPG Guide.
 * Displays live program details at top, channel rows with proportional program timeline blocks,
 * and instant tuning into CinemaPlayerScreen.
 */
@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
fun LiveTvScreen(
    session: KinoSession,
    repository: MediaRepository,
    onTuneChannel: (BaseItemDto) -> Unit,
    onPlayRecording: (BaseItemDto) -> Unit
) {
    var guide by remember { mutableStateOf<LiveTvGuideData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var focusedChannel by remember { mutableStateOf<BaseItemDto?>(null) }
    var focusedProgram by remember { mutableStateOf<BaseItemDto?>(null) }

    LaunchedEffect(session.serverUrl) {
        isLoading = true
        guide = runCatching { repository.loadLiveTvGuide(session) }.getOrNull()
        focusedChannel = guide?.channels?.firstOrNull()
        focusedProgram = focusedChannel?.id?.let { guide?.programsByChannel?.get(it)?.firstOrNull() }
        isLoading = false
    }

    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KinoPalette.Canvas)
            .padding(top = KinoMetrics.TopSafeMargin)
    ) {
        // Live TV Editorial Preview Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KinoMetrics.HorizontalMargin)
                .clip(RoundedCornerShape(10.dp))
                .background(KinoPalette.Surface1)
                .border(1.dp, KinoPalette.HairlineSubtle, RoundedCornerShape(10.dp))
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(KinoPalette.LiveRed))
                    Text(
                        text = buildString {
                            append("TV EN DIRECT")
                            focusedChannel?.let {
                                append("  ·  ")
                                if (!it.channelNumber.isNullOrBlank()) append("${it.channelNumber} ")
                                append(it.name)
                            }
                        },
                        style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.InkSecondary)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = focusedProgram?.name ?: focusedChannel?.currentProgram?.name ?: "Guide des programmes",
                    style = KinoTheme.typography.displayScreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val desc = focusedProgram?.overview ?: focusedChannel?.currentProgram?.overview
                if (!desc.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = desc,
                        style = KinoTheme.typography.bodyOverview,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            focusedChannel?.let { ch ->
                KinoPillButton(
                    label = "Regarder ${ch.name}",
                    icon = Icons.Rounded.PlayArrow,
                    emphasized = true,
                    onClick = { onTuneChannel(ch) }
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        if (isLoading && guide == null) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text("Chargement du guide TV...", style = KinoTheme.typography.metaLine)
            }
            return
        }

        val data = guide
        if (data == null || data.channels.isEmpty()) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "Aucune chaîne Live TV configurée sur ce serveur Jellyfin.",
                    style = KinoTheme.typography.bodyOverview
                )
            }
            return
        }

        // EPG Channel Grid
        LazyColumn(
            contentPadding = PaddingValues(
                start = KinoMetrics.HorizontalMargin,
                end = 36.dp,
                bottom = 44.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(data.channels, key = { it.id }) { channel ->
                val programs = data.programsByChannel[channel.id].orEmpty()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Left Channel Identifier Plate
                    com.kino.tv.core.designsystem.components.KinoTvSurface(
                        onClick = { onTuneChannel(channel) },
                        modifier = Modifier
                            .width(196.dp)
                            .height(74.dp)
                            .onFocusChanged {
                                if (it.isFocused) {
                                    focusedChannel = channel
                                    focusedProgram = programs.firstOrNull()
                                }
                            },
                        shape = RoundedCornerShape(8.dp),
                        containerColor = KinoPalette.Surface1,
                        focusedContainerColor = KinoPalette.FocusSurface,
                        contentColor = KinoPalette.InkPrimary,
                        focusedContentColor = KinoPalette.OnFocusSurface,
                        borderColor = KinoPalette.HairlineSubtle,
                        focusedBorderColor = KinoPalette.FocusSurface,
                        borderWidth = 1.dp,
                        focusedBorderWidth = 2.dp,
                        focusedScale = 1.02f
                    ) {
                        val fg = androidx.tv.material3.LocalContentColor.current
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = channel.channelNumber ?: "—",
                                style = KinoTheme.typography.techSpec.copy(
                                    fontSize = 13.sp,
                                    color = if (fg == KinoPalette.OnFocusSurface) fg else KinoPalette.Brass
                                ),
                                modifier = Modifier.width(38.dp)
                            )
                            Text(
                                text = channel.name,
                                style = KinoTheme.typography.titleCard.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = fg
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Horizontal EPG Program Timeline Blocks
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (programs.isEmpty()) {
                            item {
                                EpgProgramBlock(
                                    title = channel.currentProgram?.name ?: "Diffusion en direct",
                                    timeRange = "En cours",
                                    widthDp = 280,
                                    isLiveNow = true,
                                    onFocused = { focusedChannel = channel; focusedProgram = null },
                                    onClick = { onTuneChannel(channel) }
                                )
                            }
                        } else {
                            items(programs, key = { it.id }) { prog ->
                                val start = runCatching { Instant.parse(prog.startDate) }.getOrNull()
                                val end = runCatching { Instant.parse(prog.endDate) }.getOrNull()
                                val now = Instant.now()
                                val isLive = start != null && end != null && !now.isBefore(start) && now.isBefore(end)
                                val mins = if (start != null && end != null) {
                                    Duration.between(start, end).toMinutes().coerceIn(30L, 180L)
                                } else 60L
                                val rangeText = if (start != null && end != null) {
                                    "${timeFmt.format(start)} – ${timeFmt.format(end)}"
                                } else ""

                                EpgProgramBlock(
                                    title = prog.name,
                                    timeRange = rangeText,
                                    widthDp = (mins * 3.2f).toInt().coerceIn(190, 420),
                                    isLiveNow = isLive,
                                    onFocused = {
                                        focusedChannel = channel
                                        focusedProgram = prog
                                    },
                                    onClick = { onTuneChannel(channel) }
                                )
                            }
                        }
                    }
                }
            }

            if (data.recordings.isNotEmpty()) {
                item(key = "recordings_header") {
                    Spacer(Modifier.height(16.dp))
                    Text(text = "Enregistrements", style = KinoTheme.typography.headlineSection)
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(data.recordings, key = { it.id }) { rec ->
                            KinoWideCard(
                                item = rec,
                                imageUrl = repository.resolveImageUrl(session, rec, "Primary", 480),
                                onClick = { onPlayRecording(rec) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
private fun EpgProgramBlock(
    title: String,
    timeRange: String,
    widthDp: Int,
    isLiveNow: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    com.kino.tv.core.designsystem.components.KinoTvSurface(
        onClick = onClick,
        modifier = Modifier
            .width(widthDp.dp)
            .height(74.dp)
            .onFocusChanged { if (it.isFocused) onFocused() },
        shape = RoundedCornerShape(8.dp),
        containerColor = if (isLiveNow) KinoPalette.Surface2 else KinoPalette.Surface1,
        focusedContainerColor = KinoPalette.FocusSurface,
        contentColor = KinoPalette.InkPrimary,
        focusedContentColor = KinoPalette.OnFocusSurface,
        borderColor = if (isLiveNow) KinoPalette.BrassBorder else KinoPalette.HairlineSubtle,
        focusedBorderColor = KinoPalette.FocusSurface,
        borderWidth = 1.dp,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.02f
    ) {
        val fg = androidx.tv.material3.LocalContentColor.current
        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = title,
                style = KinoTheme.typography.titleCard.copy(color = fg),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isLiveNow) {
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (fg == KinoPalette.OnFocusSurface) fg else KinoPalette.Brass)
                    )
                }
                Text(
                    text = timeRange,
                    style = KinoTheme.typography.techSpec.copy(color = fg.copy(alpha = 0.72f))
                )
            }
        }
    }
}
