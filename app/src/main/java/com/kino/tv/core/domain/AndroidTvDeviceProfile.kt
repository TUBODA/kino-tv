package com.kino.tv.core.domain

import com.kino.tv.core.network.JellyfinApiClient
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.ServerUrlNormalizer
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.core.network.model.DeviceProfileDto
import com.kino.tv.core.network.model.DirectPlayProfileDto
import com.kino.tv.core.network.model.MediaSourceInfo
import com.kino.tv.core.network.model.MediaStream
import com.kino.tv.core.network.model.PlaybackInfoResponse
import com.kino.tv.core.network.model.SubtitleProfileDto
import com.kino.tv.core.network.model.TranscodingProfileDto

object TicksConverter {
    const val TICKS_PER_MS = 10_000L
    const val TICKS_PER_SECOND = 10_000_000L
    const val TICKS_PER_MINUTE = 600_000_000L

    fun ticksToMs(ticks: Long?): Long = ((ticks ?: 0L) / TICKS_PER_MS).coerceAtLeast(0L)

    fun msToTicks(ms: Long): Long = (ms.coerceAtLeast(0L)) * TICKS_PER_MS

    fun ticksToMinutes(ticks: Long?): Int = ((ticks ?: 0L) / TICKS_PER_MINUTE).toInt().coerceAtLeast(0)

    fun formatDuration(ticks: Long?): String {
        val totalSeconds = ((ticks ?: 0L) / TICKS_PER_SECOND).coerceAtLeast(0L)
        if (totalSeconds <= 0L) return ""
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        return when {
            hours > 0 -> "${hours}h ${minutes.toString().padStart(2, '0')}m"
            minutes > 0 -> "$minutes min"
            else -> "${totalSeconds}s"
        }
    }

    fun formatClockMs(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    fun formatRemaining(totalTicks: Long?, positionTicks: Long?): String {
        val total = totalTicks ?: 0L
        val pos = positionTicks ?: 0L
        val remaining = (total - pos).coerceAtLeast(0L)
        val minutes = ticksToMinutes(remaining)
        return when {
            minutes >= 60 -> "${minutes / 60}h ${(minutes % 60).toString().padStart(2, '0')}m rest."
            minutes > 0 -> "$minutes min rest."
            remaining > 0 -> "< 1 min rest."
            else -> ""
        }
    }
}

enum class PlayMethod(val apiValue: String, val displayLabel: String) {
    DIRECT_PLAY("DirectPlay", "Direct Play"),
    DIRECT_STREAM("DirectStream", "Direct Stream"),
    TRANSCODE("Transcode", "Transcode HLS")
}

data class ExternalSubtitleTrack(
    val streamIndex: Int,
    val label: String,
    val language: String?,
    val url: String,
    val mimeType: String,
    val isDefault: Boolean,
    val isForced: Boolean
)

data class ResolvedPlayback(
    val streamUrl: String,
    val playMethod: PlayMethod,
    val mediaSourceId: String,
    val playSessionId: String?,
    val startPositionMs: Long,
    val isHls: Boolean,
    val audioTracks: List<MediaStream>,
    val subtitleTracks: List<MediaStream>,
    val externalSubtitles: List<ExternalSubtitleTrack>,
    val selectedAudioIndex: Int?,
    val selectedSubtitleIndex: Int?,
    val container: String?,
    val bitrate: Int?
)

object AndroidTvDeviceProfile {

    fun build(
        maxBitrateMbps: Int = 120,
        preferDirectPlay: Boolean = true
    ): DeviceProfileDto {
        val bitrateBps = (maxBitrateMbps.coerceIn(4, 200)) * 1_000_000
        val directPlay = if (preferDirectPlay) {
            listOf(
                DirectPlayProfileDto(
                    container = "mp4,m4v,mkv,webm,mov,ts,m2ts",
                    type = "Video",
                    videoCodec = "hevc,h264,vp9,av1,mpeg2video",
                    audioCodec = "aac,ac3,eac3,dts,truehd,opus,flac,mp3,vorbis,pcm_s16le,pcm_s24le"
                ),
                DirectPlayProfileDto(
                    container = "flac,mp3,aac,m4a,ogg,opus,wav,webm",
                    type = "Audio"
                )
            )
        } else {
            listOf(
                DirectPlayProfileDto(
                    container = "flac,mp3,aac,m4a,ogg,opus,wav",
                    type = "Audio"
                )
            )
        }

        val transcoding = listOf(
            TranscodingProfileDto(
                container = "ts",
                type = "Video",
                videoCodec = "hevc,h264",
                audioCodec = "aac,eac3,ac3",
                protocol = "hls",
                maxAudioChannels = "6"
            ),
            TranscodingProfileDto(
                container = "ts",
                type = "Audio",
                audioCodec = "aac",
                protocol = "hls",
                maxAudioChannels = "2"
            )
        )

        val subtitles = listOf(
            SubtitleProfileDto("vtt", "External"),
            SubtitleProfileDto("srt", "External"),
            SubtitleProfileDto("srt", "Embed"),
            SubtitleProfileDto("ass", "Embed"),
            SubtitleProfileDto("ssa", "Embed"),
            SubtitleProfileDto("subrip", "Embed"),
            SubtitleProfileDto("pgssub", "Embed"),
            SubtitleProfileDto("dvdsub", "Embed")
        )

        return DeviceProfileDto(
            name = "Kino Android TV",
            maxStreamingBitrate = bitrateBps,
            maxStaticBitrate = bitrateBps,
            directPlayProfiles = directPlay,
            transcodingProfiles = transcoding,
            subtitleProfiles = subtitles
        )
    }
}

object PlaybackUrlResolver {

    fun resolve(
        session: KinoSession,
        item: BaseItemDto,
        playbackInfo: PlaybackInfoResponse,
        apiClient: JellyfinApiClient,
        preferredMediaSourceId: String? = null,
        preferredAudioIndex: Int? = null,
        preferredSubtitleIndex: Int? = null,
        forceTranscode: Boolean = false
    ): ResolvedPlayback? {
        val source: MediaSourceInfo = playbackInfo.mediaSources
            .firstOrNull { it.id == preferredMediaSourceId }
            ?: playbackInfo.mediaSources.firstOrNull()
            ?: item.mediaSources.firstOrNull()
            ?: return null

        val sourceId = source.id.ifBlank { item.id }
        val audioStreams = source.mediaStreams.filter { it.type.equals("Audio", true) }
        val subtitleStreams = source.mediaStreams.filter { it.type.equals("Subtitle", true) }

        val chosenAudio = preferredAudioIndex
            ?: source.defaultAudioStreamIndex
            ?: audioStreams.firstOrNull { it.isDefault }?.index
            ?: audioStreams.firstOrNull()?.index

        val chosenSub = preferredSubtitleIndex ?: source.defaultSubtitleStreamIndex

        val (url, method, isHls) = when {
            !forceTranscode && source.supportsDirectPlay -> Triple(
                apiClient.directVideoUrl(session, item.id, sourceId),
                PlayMethod.DIRECT_PLAY,
                false
            )
            !forceTranscode && source.supportsDirectStream && !source.directStreamUrl.isNullOrBlank() -> Triple(
                ServerUrlNormalizer.resolvePath(session.serverUrl, source.directStreamUrl),
                PlayMethod.DIRECT_STREAM,
                source.directStreamUrl.contains(".m3u8", ignoreCase = true)
            )
            !source.transcodingUrl.isNullOrBlank() -> Triple(
                ServerUrlNormalizer.resolvePath(session.serverUrl, source.transcodingUrl),
                PlayMethod.TRANSCODE,
                source.transcodingUrl.contains(".m3u8", ignoreCase = true) ||
                    source.transcodingSubProtocol.equals("hls", ignoreCase = true)
            )
            else -> Triple(
                apiClient.directVideoUrl(session, item.id, sourceId),
                PlayMethod.DIRECT_PLAY,
                false
            )
        }

        val externalSubs = subtitleStreams
            .filter { it.isExternal || !it.deliveryUrl.isNullOrBlank() }
            .map { stream ->
                val subUrl = if (!stream.deliveryUrl.isNullOrBlank()) {
                    ServerUrlNormalizer.resolvePath(session.serverUrl, stream.deliveryUrl)
                } else {
                    apiClient.subtitleUrl(session, item.id, sourceId, stream.index, "vtt")
                }
                val mime = when {
                    subUrl.endsWith(".srt", ignoreCase = true) -> "application/x-subrip"
                    subUrl.endsWith(".ass", ignoreCase = true) || subUrl.endsWith(".ssa", ignoreCase = true) -> "text/x-ssa"
                    else -> "text/vtt"
                }
                ExternalSubtitleTrack(
                    streamIndex = stream.index,
                    label = stream.displayTitle ?: stream.title ?: stream.language?.uppercase() ?: "Sous-titre #${stream.index}",
                    language = stream.language,
                    url = subUrl,
                    mimeType = mime,
                    isDefault = stream.index == chosenSub,
                    isForced = stream.isForced
                )
            }

        return ResolvedPlayback(
            streamUrl = url,
            playMethod = method,
            mediaSourceId = sourceId,
            playSessionId = playbackInfo.playSessionId,
            startPositionMs = TicksConverter.ticksToMs(item.userData?.playbackPositionTicks),
            isHls = isHls,
            audioTracks = audioStreams,
            subtitleTracks = subtitleStreams,
            externalSubtitles = externalSubs,
            selectedAudioIndex = chosenAudio,
            selectedSubtitleIndex = chosenSub,
            container = source.container,
            bitrate = source.bitrate
        )
    }
}
