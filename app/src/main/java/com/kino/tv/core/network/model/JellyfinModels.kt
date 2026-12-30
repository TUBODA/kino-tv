package com.kino.tv.core.network.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PublicSystemInfo(
    @SerialName("Id") val id: String = "",
    @SerialName("ServerName") val serverName: String = "Jellyfin",
    @SerialName("Version") val version: String = "",
    @SerialName("LocalAddress") val localAddress: String? = null,
    @SerialName("ProductName") val productName: String? = null
)

@Serializable
data class PublicUserDto(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("HasPassword") val hasPassword: Boolean = true,
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null
)

@Serializable
data class AuthByNameRequest(
    @SerialName("Username") val username: String,
    @SerialName("Pw") val password: String
)

@Serializable
data class QuickConnectAuthRequest(
    @SerialName("Secret") val secret: String
)

@Serializable
data class QuickConnectResult(
    @SerialName("Authenticated") val authenticated: Boolean = false,
    @SerialName("Secret") val secret: String = "",
    @SerialName("Code") val code: String = "",
    @SerialName("DateAdded") val dateAdded: String? = null
)

@Serializable
data class AuthResponse(
    @SerialName("User") val user: UserDto = UserDto(),
    @SerialName("AccessToken") val accessToken: String = "",
    @SerialName("ServerId") val serverId: String = ""
)

@Serializable
data class UserDto(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null
)

@Serializable
data class ItemsResponse(
    @SerialName("Items") val items: List<BaseItemDto> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
    @SerialName("StartIndex") val startIndex: Int = 0
)

@Serializable
data class Filters2Response(
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("Tags") val tags: List<String> = emptyList(),
    @SerialName("OfficialRatings") val officialRatings: List<String> = emptyList(),
    @SerialName("Years") val years: List<Int> = emptyList()
)

@Serializable
data class BaseItemDto(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("OriginalTitle") val originalTitle: String? = null,
    @SerialName("SortName") val sortName: String? = null,
    @SerialName("Type") val type: String = "",
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("MediaType") val mediaType: String? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("Taglines") val taglines: List<String> = emptyList(),
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("Tags") val tags: List<String> = emptyList(),
    @SerialName("Studios") val studios: List<NameGuidPair> = emptyList(),
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("PremiereDate") val premiereDate: String? = null,
    @SerialName("EndDate") val endDate: String? = null,
    @SerialName("StartDate") val startDate: String? = null,
    @SerialName("DateCreated") val dateCreated: String? = null,
    @SerialName("OfficialRating") val officialRating: String? = null,
    @SerialName("CommunityRating") val communityRating: Double? = null,
    @SerialName("CriticRating") val criticRating: Double? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeasonId") val seasonId: String? = null,
    @SerialName("SeasonName") val seasonName: String? = null,
    @SerialName("AlbumId") val albumId: String? = null,
    @SerialName("Album") val album: String? = null,
    @SerialName("AlbumArtist") val albumArtist: String? = null,
    @SerialName("Artists") val artists: List<String> = emptyList(),
    @SerialName("ArtistItems") val artistItems: List<NameGuidPair> = emptyList(),
    @SerialName("ChildCount") val childCount: Int? = null,
    @SerialName("RecursiveItemCount") val recursiveItemCount: Int? = null,
    @SerialName("Container") val container: String? = null,
    @SerialName("VideoType") val videoType: String? = null,
    @SerialName("HasSubtitles") val hasSubtitles: Boolean? = null,
    @SerialName("IsHD") val isHd: Boolean? = null,
    @SerialName("Width") val width: Int? = null,
    @SerialName("Height") val height: Int? = null,
    @SerialName("CameraMake") val cameraMake: String? = null,
    @SerialName("CameraModel") val cameraModel: String? = null,
    @SerialName("ExposureTime") val exposureTime: Double? = null,
    @SerialName("Aperture") val aperture: Double? = null,
    @SerialName("IsoSpeedRating") val isoSpeedRating: Int? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    @SerialName("BackdropImageTags") val backdropImageTags: List<String> = emptyList(),
    @SerialName("ParentBackdropImageTags") val parentBackdropImageTags: List<String> = emptyList(),
    @SerialName("ParentBackdropItemId") val parentBackdropItemId: String? = null,
    @SerialName("ParentLogoItemId") val parentLogoItemId: String? = null,
    @SerialName("ParentLogoImageTag") val parentLogoImageTag: String? = null,
    @SerialName("ImageBlurHashes") val imageBlurHashes: Map<String, Map<String, String>> = emptyMap(),
    @SerialName("UserData") val userData: UserItemDataDto? = null,
    @SerialName("MediaSources") val mediaSources: List<MediaSourceInfo> = emptyList(),
    @SerialName("MediaStreams") val mediaStreams: List<MediaStream> = emptyList(),
    @SerialName("Chapters") val chapters: List<ChapterInfo> = emptyList(),
    @SerialName("People") val people: List<BaseItemPerson> = emptyList(),
    @SerialName("ProviderIds") val providerIds: Map<String, String> = emptyMap(),
    @SerialName("ChannelNumber") val channelNumber: String? = null,
    @SerialName("ChannelId") val channelId: String? = null,
    @SerialName("ChannelName") val channelName: String? = null,
    @SerialName("CurrentProgram") val currentProgram: LiveTvProgramSummary? = null,
    @SerialName("Path") val path: String? = null
) {
    val allStreams: List<MediaStream>
        get() = mediaSources.firstOrNull()?.mediaStreams?.takeIf { it.isNotEmpty() } ?: mediaStreams

    val primaryVideoStream: MediaStream?
        get() = allStreams.firstOrNull { it.type.equals("Video", ignoreCase = true) }

    val audioStreams: List<MediaStream>
        get() = allStreams.filter { it.type.equals("Audio", ignoreCase = true) }

    val subtitleStreams: List<MediaStream>
        get() = allStreams.filter { it.type.equals("Subtitle", ignoreCase = true) }

    val primaryBlurHash: String?
        get() = imageTags["Primary"]?.let { tag -> imageBlurHashes["Primary"]?.get(tag) }
            ?: imageBlurHashes["Primary"]?.values?.firstOrNull()

    val backdropBlurHash: String?
        get() = backdropImageTags.firstOrNull()?.let { tag -> imageBlurHashes["Backdrop"]?.get(tag) }
            ?: imageBlurHashes["Backdrop"]?.values?.firstOrNull()
            ?: primaryBlurHash

    val playedFraction: Float
        get() {
            val pos = userData?.playbackPositionTicks ?: 0L
            val dur = runTimeTicks ?: 0L
            if (pos <= 0L || dur <= 0L) return 0f
            return (pos.toDouble() / dur.toDouble()).toFloat().coerceIn(0f, 1f)
        }
}

@Serializable
data class LiveTvProgramSummary(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Overview") val overview: String? = null,
    @SerialName("StartDate") val startDate: String? = null,
    @SerialName("EndDate") val endDate: String? = null,
    @SerialName("ChannelId") val channelId: String? = null
)

@Serializable
data class NameGuidPair(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = ""
)

@Serializable
data class UserItemDataDto(
    @SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long = 0L,
    @SerialName("PlayCount") val playCount: Int = 0,
    @SerialName("IsFavorite") val isFavorite: Boolean = false,
    @SerialName("Played") val played: Boolean = false,
    @SerialName("UnplayedItemCount") val unplayedItemCount: Int? = null,
    @SerialName("PlayedPercentage") val playedPercentage: Double? = null,
    @SerialName("LastPlayedDate") val lastPlayedDate: String? = null
)

@Serializable
data class MediaSourceInfo(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String? = null,
    @SerialName("Container") val container: String? = null,
    @SerialName("Size") val size: Long? = null,
    @SerialName("Bitrate") val bitrate: Int? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("SupportsDirectPlay") val supportsDirectPlay: Boolean = false,
    @SerialName("SupportsDirectStream") val supportsDirectStream: Boolean = false,
    @SerialName("SupportsTranscoding") val supportsTranscoding: Boolean = false,
    @SerialName("TranscodingUrl") val transcodingUrl: String? = null,
    @SerialName("TranscodingSubProtocol") val transcodingSubProtocol: String? = null,
    @SerialName("TranscodingContainer") val transcodingContainer: String? = null,
    @SerialName("DirectStreamUrl") val directStreamUrl: String? = null,
    @SerialName("DefaultAudioStreamIndex") val defaultAudioStreamIndex: Int? = null,
    @SerialName("DefaultSubtitleStreamIndex") val defaultSubtitleStreamIndex: Int? = null,
    @SerialName("MediaStreams") val mediaStreams: List<MediaStream> = emptyList(),
    @SerialName("ETag") val eTag: String? = null
)

@Serializable
data class MediaStream(
    @SerialName("Index") val index: Int = 0,
    @SerialName("Type") val type: String = "",
    @SerialName("Codec") val codec: String? = null,
    @SerialName("Language") val language: String? = null,
    @SerialName("DisplayTitle") val displayTitle: String? = null,
    @SerialName("Title") val title: String? = null,
    @SerialName("ChannelLayout") val channelLayout: String? = null,
    @SerialName("Channels") val channels: Int? = null,
    @SerialName("Width") val width: Int? = null,
    @SerialName("Height") val height: Int? = null,
    @SerialName("BitRate") val bitRate: Int? = null,
    @SerialName("AverageFrameRate") val averageFrameRate: Float? = null,
    @SerialName("VideoRange") val videoRange: String? = null,
    @SerialName("VideoRangeType") val videoRangeType: String? = null,
    @SerialName("Profile") val profile: String? = null,
    @SerialName("IsDefault") val isDefault: Boolean = false,
    @SerialName("IsForced") val isForced: Boolean = false,
    @SerialName("IsExternal") val isExternal: Boolean = false,
    @SerialName("DeliveryUrl") val deliveryUrl: String? = null
) {
    val is4K: Boolean
        get() = (width ?: 0) >= 3800 || (height ?: 0) >= 2100

    val isHdrOrDolbyVision: Boolean
        get() {
            val range = (videoRangeType ?: videoRange).orEmpty()
            return range.contains("HDR", ignoreCase = true) ||
                range.contains("DOVI", ignoreCase = true) ||
                range.contains("Dolby", ignoreCase = true) ||
                range.contains("HLG", ignoreCase = true)
        }

    val isDolbyVision: Boolean
        get() {
            val range = (videoRangeType ?: videoRange).orEmpty()
            return range.contains("DOVI", ignoreCase = true) || range.contains("Dolby", ignoreCase = true)
        }

    val isAtmosOrSurround: Boolean
        get() {
            val titleText = "${displayTitle.orEmpty()} ${title.orEmpty()} ${profile.orEmpty()}"
            return (channels ?: 0) >= 6 ||
                titleText.contains("Atmos", ignoreCase = true) ||
                titleText.contains("TrueHD", ignoreCase = true) ||
                titleText.contains("DTS", ignoreCase = true)
        }
}

@Serializable
data class ChapterInfo(
    @SerialName("StartPositionTicks") val startPositionTicks: Long = 0L,
    @SerialName("Name") val name: String? = null,
    @SerialName("ImageTag") val imageTag: String? = null
)

@Serializable
data class BaseItemPerson(
    @SerialName("Id") val id: String = "",
    @SerialName("Name") val name: String = "",
    @SerialName("Role") val role: String? = null,
    @SerialName("Type") val type: String = "",
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null
)

@Serializable
data class PlaybackInfoRequest(
    @SerialName("UserId") val userId: String,
    @SerialName("MaxStreamingBitrate") val maxStreamingBitrate: Int = 120_000_000,
    @SerialName("StartTimeTicks") val startTimeTicks: Long? = null,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int? = null,
    @SerialName("SubtitleStreamIndex") val subtitleStreamIndex: Int? = null,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
    @SerialName("AutoOpenLiveStream") val autoOpenLiveStream: Boolean = true,
    @SerialName("DeviceProfile") val deviceProfile: DeviceProfileDto
)

@Serializable
data class PlaybackInfoResponse(
    @SerialName("MediaSources") val mediaSources: List<MediaSourceInfo> = emptyList(),
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("ErrorCode") val errorCode: String? = null
)

@Serializable
data class DeviceProfileDto(
    @SerialName("Name") val name: String = "Kino Android TV",
    @SerialName("MaxStreamingBitrate") val maxStreamingBitrate: Int = 120_000_000,
    @SerialName("MaxStaticBitrate") val maxStaticBitrate: Int = 120_000_000,
    @SerialName("MusicStreamingTranscodingBitrate") val musicStreamingTranscodingBitrate: Int = 384_000,
    @SerialName("DirectPlayProfiles") val directPlayProfiles: List<DirectPlayProfileDto> = emptyList(),
    @SerialName("TranscodingProfiles") val transcodingProfiles: List<TranscodingProfileDto> = emptyList(),
    @SerialName("SubtitleProfiles") val subtitleProfiles: List<SubtitleProfileDto> = emptyList()
)

@Serializable
data class DirectPlayProfileDto(
    @SerialName("Container") val container: String,
    @SerialName("Type") val type: String,
    @SerialName("VideoCodec") val videoCodec: String? = null,
    @SerialName("AudioCodec") val audioCodec: String? = null
)

@Serializable
data class TranscodingProfileDto(
    @SerialName("Container") val container: String,
    @SerialName("Type") val type: String,
    @SerialName("VideoCodec") val videoCodec: String? = null,
    @SerialName("AudioCodec") val audioCodec: String? = null,
    @SerialName("Protocol") val protocol: String = "hls",
    @SerialName("Context") val context: String = "Streaming",
    @SerialName("MaxAudioChannels") val maxAudioChannels: String = "6",
    @SerialName("SegmentLength") val segmentLength: Int = 6,
    @SerialName("MinSegments") val minSegments: Int = 2,
    @SerialName("BreakOnNonKeyFrames") val breakOnNonKeyFrames: Boolean = true
)

@Serializable
data class SubtitleProfileDto(
    @SerialName("Format") val format: String,
    @SerialName("Method") val method: String
)

@Serializable
data class PlaybackStartInfo(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("PlayMethod") val playMethod: String = "DirectPlay",
    @SerialName("PositionTicks") val positionTicks: Long = 0L,
    @SerialName("CanSeek") val canSeek: Boolean = true,
    @SerialName("IsPaused") val isPaused: Boolean = false,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int? = null,
    @SerialName("SubtitleStreamIndex") val subtitleStreamIndex: Int? = null
)

@Serializable
data class PlaybackProgressInfo(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("PlayMethod") val playMethod: String = "DirectPlay",
    @SerialName("PositionTicks") val positionTicks: Long = 0L,
    @SerialName("IsPaused") val isPaused: Boolean = false,
    @SerialName("AudioStreamIndex") val audioStreamIndex: Int? = null,
    @SerialName("SubtitleStreamIndex") val subtitleStreamIndex: Int? = null
)

@Serializable
data class PlaybackStopInfo(
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String? = null,
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("PositionTicks") val positionTicks: Long = 0L
)

@Serializable
data class MediaSegmentsResponse(
    @SerialName("Items") val items: List<MediaSegmentDto> = emptyList()
)

@Serializable
data class MediaSegmentDto(
    @SerialName("Id") val id: String = "",
    @SerialName("ItemId") val itemId: String = "",
    @SerialName("Type") val type: String = "",
    @SerialName("StartTicks") val startTicks: Long = 0L,
    @SerialName("EndTicks") val endTicks: Long = 0L
)

@Serializable
data class LyricDto(
    @SerialName("Lyrics") val lyrics: List<LyricLineDto> = emptyList()
)

@Serializable
data class LyricLineDto(
    @SerialName("Text") val text: String = "",
    @SerialName("Start") val startTicks: Long? = null
)

@Serializable
data class LiveTvProgramsRequest(
    @SerialName("ChannelIds") val channelIds: List<String>,
    @SerialName("UserId") val userId: String,
    @SerialName("MinEndDate") val minEndDate: String,
    @SerialName("MaxStartDate") val maxStartDate: String,
    @SerialName("EnableImages") val enableImages: Boolean = true,
    @SerialName("SortBy") val sortBy: List<String> = listOf("StartDate")
)
