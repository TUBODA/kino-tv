package com.kino.tv.core.network

import com.kino.tv.core.network.model.AuthByNameRequest
import com.kino.tv.core.network.model.AuthResponse
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.core.network.model.DeviceProfileDto
import com.kino.tv.core.network.model.Filters2Response
import com.kino.tv.core.network.model.ItemsResponse
import com.kino.tv.core.network.model.LiveTvProgramsRequest
import com.kino.tv.core.network.model.LyricDto
import com.kino.tv.core.network.model.MediaSegmentDto
import com.kino.tv.core.network.model.MediaSegmentsResponse
import com.kino.tv.core.network.model.PlaybackInfoRequest
import com.kino.tv.core.network.model.PlaybackInfoResponse
import com.kino.tv.core.network.model.PlaybackProgressInfo
import com.kino.tv.core.network.model.PlaybackStartInfo
import com.kino.tv.core.network.model.PlaybackStopInfo
import com.kino.tv.core.network.model.PublicSystemInfo
import com.kino.tv.core.network.model.PublicUserDto
import com.kino.tv.core.network.model.QuickConnectAuthRequest
import com.kino.tv.core.network.model.QuickConnectResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class KinoSession(
    val serverId: String,
    val serverName: String,
    val serverUrl: String,
    val userId: String,
    val username: String,
    val accessToken: String,
    val isDemo: Boolean = false
)

data class ResolvedServer(
    val baseUrl: String,
    val info: PublicSystemInfo
)

data class ItemsQuery(
    val parentId: String? = null,
    val includeItemTypes: List<String> = emptyList(),
    val recursive: Boolean = true,
    val startIndex: Int = 0,
    val limit: Int = 60,
    val sortBy: List<String> = listOf("SortName"),
    val sortOrder: String = "Ascending",
    val filters: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val years: List<Int> = emptyList(),
    val tags: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val officialRatings: List<String> = emptyList(),
    val is4K: Boolean? = null,
    val hasSubtitles: Boolean? = null,
    val minCommunityRating: Double? = null,
    val nameStartsWith: String? = null,
    val searchTerm: String? = null,
    val personIds: List<String> = emptyList(),
    val collapseBoxSetItems: Boolean? = null,
    val fields: List<String> = DEFAULT_ITEM_FIELDS
) {
    companion object {
        val DEFAULT_ITEM_FIELDS = listOf(
            "Overview",
            "Genres",
            "Tags",
            "Studios",
            "Taglines",
            "MediaSources",
            "MediaStreams",
            "BackdropImageTags",
            "DateCreated",
            "RunTimeTicks",
            "UserData",
            "ChildCount",
            "RecursiveItemCount",
            "ProviderIds",
            "OfficialRating"
        )
    }
}

class JellyfinApiException(
    val statusCode: Int,
    override val message: String
) : IOException("Jellyfin HTTP $statusCode: $message")

/**
 * Ultra-lean, typed Jellyfin REST client backed by OkHttp + Kotlinx Serialization.
 * Targets 100% compatibility across Jellyfin 10.9, 10.10, and 10.11+ servers.
 */
class JellyfinApiClient(
    private val deviceName: String,
    private val deviceId: String,
    private val appVersion: String = "0.1.0",
    private val httpClient: OkHttpClient = defaultHttpClient(),
    val json: Json = defaultJson()
) {
    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultJson(): Json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    // region Server Discovery & Auth

    suspend fun probeServer(rawInput: String): ResolvedServer {
        val candidates = ServerUrlNormalizer.candidateUrls(rawInput)
        if (candidates.isEmpty()) {
            throw IOException("Adresse serveur invalide : $rawInput")
        }
        var lastError: Throwable? = null
        for (candidate in candidates) {
            try {
                val info = getPublicSystemInfo(candidate)
                return ResolvedServer(baseUrl = candidate, info = info)
            } catch (t: Throwable) {
                lastError = t
            }
        }
        throw IOException(
            "Impossible de joindre un serveur Jellyfin à l'adresse « $rawInput »",
            lastError
        )
    }

    suspend fun getPublicSystemInfo(baseUrl: String): PublicSystemInfo =
        getJson(buildUrl(baseUrl, "System/Info/Public"), token = null)

    suspend fun getPublicUsers(baseUrl: String): List<PublicUserDto> =
        getJson(buildUrl(baseUrl, "Users/Public"), token = null)

    suspend fun authenticateByName(
        baseUrl: String,
        username: String,
        password: String
    ): AuthResponse = postJson(
        url = buildUrl(baseUrl, "Users/AuthenticateByName"),
        body = AuthByNameRequest(username = username, password = password),
        token = null
    )

    suspend fun isQuickConnectEnabled(baseUrl: String): Boolean = runCatching {
        val raw = executeString(
            Request.Builder()
                .url(buildUrl(baseUrl, "QuickConnect/Enabled"))
                .header("Authorization", authHeader(null))
                .get()
                .build()
        )
        raw.trim().equals("true", ignoreCase = true)
    }.getOrDefault(false)

    suspend fun initiateQuickConnect(baseUrl: String): QuickConnectResult =
        postEmptyForJson(buildUrl(baseUrl, "QuickConnect/Initiate"), token = null)

    suspend fun pollQuickConnect(baseUrl: String, secret: String): QuickConnectResult {
        val url = buildUrl(baseUrl, "QuickConnect/Connect") {
            addQueryParameter("secret", secret)
        }
        return getJson(url, token = null)
    }

    suspend fun authenticateWithQuickConnect(baseUrl: String, secret: String): AuthResponse =
        postJson(
            url = buildUrl(baseUrl, "Users/AuthenticateWithQuickConnect"),
            body = QuickConnectAuthRequest(secret = secret),
            token = null
        )

    // endregion

    // region Libraries, Home & Universal Item Queries

    suspend fun getUserViews(session: KinoSession): List<BaseItemDto> {
        val response: ItemsResponse = getJson(
            buildUrl(session.serverUrl, "Users/${session.userId}/Views"),
            token = session.accessToken
        )
        return response.items
    }

    suspend fun getResumeItems(session: KinoSession, limit: Int = 16): List<BaseItemDto> {
        val url = buildUrl(session.serverUrl, "Users/${session.userId}/Items/Resume") {
            addQueryParameter("Limit", limit.toString())
            addQueryParameter("Recursive", "true")
            addQueryParameter("Fields", ItemsQuery.DEFAULT_ITEM_FIELDS.joinToString(","))
            addQueryParameter("EnableImageTypes", "Primary,Backdrop,Thumb,Logo")
            addQueryParameter("MediaTypes", "Video")
        }
        return getJson<ItemsResponse>(url, token = session.accessToken).items
    }

    suspend fun getNextUp(session: KinoSession, limit: Int = 16): List<BaseItemDto> {
        val url = buildUrl(session.serverUrl, "Shows/NextUp") {
            addQueryParameter("UserId", session.userId)
            addQueryParameter("Limit", limit.toString())
            addQueryParameter("Fields", ItemsQuery.DEFAULT_ITEM_FIELDS.joinToString(","))
            addQueryParameter("EnableImageTypes", "Primary,Backdrop,Thumb,Logo")
        }
        return getJson<ItemsResponse>(url, token = session.accessToken).items
    }

    suspend fun getLatestItems(
        session: KinoSession,
        parentId: String? = null,
        limit: Int = 18
    ): List<BaseItemDto> {
        val url = buildUrl(session.serverUrl, "Users/${session.userId}/Items/Latest") {
            parentId?.let { addQueryParameter("ParentId", it) }
            addQueryParameter("Limit", limit.toString())
            addQueryParameter("Fields", ItemsQuery.DEFAULT_ITEM_FIELDS.joinToString(","))
            addQueryParameter("EnableImageTypes", "Primary,Backdrop,Thumb,Logo")
            addQueryParameter("GroupItems", "true")
        }
        return getJson(url, token = session.accessToken)
    }

    suspend fun getItems(session: KinoSession, query: ItemsQuery): ItemsResponse {
        val url = buildItemsUrl(session, query)
        return getJson(url, token = session.accessToken)
    }

    fun buildItemsUrl(session: KinoSession, query: ItemsQuery): HttpUrl =
        buildUrl(session.serverUrl, "Users/${session.userId}/Items") {
            query.parentId?.let { addQueryParameter("ParentId", it) }
            if (query.includeItemTypes.isNotEmpty()) {
                addQueryParameter("IncludeItemTypes", query.includeItemTypes.joinToString(","))
            }
            addQueryParameter("Recursive", query.recursive.toString())
            addQueryParameter("StartIndex", query.startIndex.toString())
            addQueryParameter("Limit", query.limit.toString())
            if (query.sortBy.isNotEmpty()) {
                addQueryParameter("SortBy", query.sortBy.joinToString(","))
                addQueryParameter("SortOrder", query.sortOrder)
            }
            if (query.filters.isNotEmpty()) {
                addQueryParameter("Filters", query.filters.joinToString(","))
            }
            if (query.genres.isNotEmpty()) {
                addQueryParameter("Genres", query.genres.joinToString("|"))
            }
            if (query.years.isNotEmpty()) {
                addQueryParameter("Years", query.years.joinToString(","))
            }
            if (query.tags.isNotEmpty()) {
                addQueryParameter("Tags", query.tags.joinToString("|"))
            }
            if (query.studios.isNotEmpty()) {
                addQueryParameter("Studios", query.studios.joinToString("|"))
            }
            if (query.officialRatings.isNotEmpty()) {
                addQueryParameter("OfficialRatings", query.officialRatings.joinToString("|"))
            }
            query.is4K?.let { addQueryParameter("Is4K", it.toString()) }
            query.hasSubtitles?.let { addQueryParameter("HasSubtitles", it.toString()) }
            query.minCommunityRating?.let { addQueryParameter("MinCommunityRating", it.toString()) }
            query.nameStartsWith?.takeIf { it.isNotBlank() }?.let {
                if (it == "#") {
                    addQueryParameter("NameLessThan", "A")
                } else {
                    addQueryParameter("NameStartsWith", it)
                }
            }
            query.searchTerm?.takeIf { it.isNotBlank() }?.let {
                addQueryParameter("SearchTerm", it)
            }
            if (query.personIds.isNotEmpty()) {
                addQueryParameter("PersonIds", query.personIds.joinToString(","))
            }
            query.collapseBoxSetItems?.let {
                addQueryParameter("CollapseBoxSetItems", it.toString())
            }
            if (query.fields.isNotEmpty()) {
                addQueryParameter("Fields", query.fields.joinToString(","))
            }
            addQueryParameter("EnableImageTypes", "Primary,Backdrop,Thumb,Logo")
        }

    suspend fun getLibraryFilters(session: KinoSession, parentId: String?): Filters2Response {
        val url = buildUrl(session.serverUrl, "Items/Filters2") {
            addQueryParameter("UserId", session.userId)
            parentId?.let { addQueryParameter("ParentId", it) }
            addQueryParameter("Recursive", "true")
        }
        return getJson(url, token = session.accessToken)
    }

    suspend fun getItemDetail(session: KinoSession, itemId: String): BaseItemDto {
        val url = buildUrl(session.serverUrl, "Users/${session.userId}/Items/$itemId") {
            addQueryParameter(
                "Fields",
                (ItemsQuery.DEFAULT_ITEM_FIELDS + listOf("Chapters", "People", "Path")).joinToString(",")
            )
        }
        return getJson(url, token = session.accessToken)
    }

    suspend fun getSeasons(session: KinoSession, seriesId: String): List<BaseItemDto> {
        val url = buildUrl(session.serverUrl, "Shows/$seriesId/Seasons") {
            addQueryParameter("UserId", session.userId)
            addQueryParameter("Fields", "Overview,UserData,ChildCount,ImageTags")
        }
        return getJson<ItemsResponse>(url, token = session.accessToken).items
    }

    suspend fun getEpisodes(
        session: KinoSession,
        seriesId: String,
        seasonId: String? = null
    ): List<BaseItemDto> {
        val url = buildUrl(session.serverUrl, "Shows/$seriesId/Episodes") {
            addQueryParameter("UserId", session.userId)
            seasonId?.let { addQueryParameter("SeasonId", it) }
            addQueryParameter("Fields", ItemsQuery.DEFAULT_ITEM_FIELDS.joinToString(","))
        }
        return getJson<ItemsResponse>(url, token = session.accessToken).items
    }

    suspend fun getSimilarItems(
        session: KinoSession,
        itemId: String,
        limit: Int = 14
    ): List<BaseItemDto> {
        val url = buildUrl(session.serverUrl, "Items/$itemId/Similar") {
            addQueryParameter("UserId", session.userId)
            addQueryParameter("Limit", limit.toString())
            addQueryParameter("Fields", "Overview,ProductionYear,CommunityRating,UserData")
        }
        return getJson<ItemsResponse>(url, token = session.accessToken).items
    }

    suspend fun getMediaSegments(session: KinoSession, itemId: String): List<MediaSegmentDto> =
        runCatching {
            val url = buildUrl(session.serverUrl, "MediaSegments/$itemId")
            getJson<MediaSegmentsResponse>(url, token = session.accessToken).items
        }.getOrDefault(emptyList())

    // endregion

    // region Playback, Progress & User State

    suspend fun getPlaybackInfo(
        session: KinoSession,
        itemId: String,
        deviceProfile: DeviceProfileDto,
        mediaSourceId: String? = null,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        startTimeTicks: Long? = null,
        maxBitrate: Int = 120_000_000
    ): PlaybackInfoResponse {
        val url = buildUrl(session.serverUrl, "Items/$itemId/PlaybackInfo") {
            addQueryParameter("UserId", session.userId)
        }
        return postJson(
            url = url,
            body = PlaybackInfoRequest(
                userId = session.userId,
                maxStreamingBitrate = maxBitrate,
                startTimeTicks = startTimeTicks,
                audioStreamIndex = audioStreamIndex,
                subtitleStreamIndex = subtitleStreamIndex,
                mediaSourceId = mediaSourceId,
                deviceProfile = deviceProfile
            ),
            token = session.accessToken
        )
    }

    suspend fun reportPlaybackStart(session: KinoSession, info: PlaybackStartInfo) {
        runCatching {
            postJsonNoResponse(
                url = buildUrl(session.serverUrl, "Sessions/Playing"),
                body = info,
                token = session.accessToken
            )
        }
    }

    suspend fun reportPlaybackProgress(session: KinoSession, info: PlaybackProgressInfo) {
        runCatching {
            postJsonNoResponse(
                url = buildUrl(session.serverUrl, "Sessions/Playing/Progress"),
                body = info,
                token = session.accessToken
            )
        }
    }

    suspend fun reportPlaybackStopped(session: KinoSession, info: PlaybackStopInfo) {
        runCatching {
            postJsonNoResponse(
                url = buildUrl(session.serverUrl, "Sessions/Playing/Stopped"),
                body = info,
                token = session.accessToken
            )
        }
    }

    suspend fun setPlayed(session: KinoSession, itemId: String, played: Boolean) {
        val url = buildUrl(session.serverUrl, "Users/${session.userId}/PlayedItems/$itemId")
        if (played) {
            executeEmpty(
                Request.Builder()
                    .url(url)
                    .header("Authorization", authHeader(session.accessToken))
                    .post("".toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            )
        } else {
            executeEmpty(
                Request.Builder()
                    .url(url)
                    .header("Authorization", authHeader(session.accessToken))
                    .delete()
                    .build()
            )
        }
    }

    suspend fun setFavorite(session: KinoSession, itemId: String, favorite: Boolean) {
        val url = buildUrl(session.serverUrl, "Users/${session.userId}/FavoriteItems/$itemId")
        if (favorite) {
            executeEmpty(
                Request.Builder()
                    .url(url)
                    .header("Authorization", authHeader(session.accessToken))
                    .post("".toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            )
        } else {
            executeEmpty(
                Request.Builder()
                    .url(url)
                    .header("Authorization", authHeader(session.accessToken))
                    .delete()
                    .build()
            )
        }
    }

    // endregion

    // region Music & Live TV

    suspend fun getInstantMix(
        session: KinoSession,
        itemId: String,
        limit: Int = 30
    ): List<BaseItemDto> {
        val url = buildUrl(session.serverUrl, "Items/$itemId/InstantMix") {
            addQueryParameter("UserId", session.userId)
            addQueryParameter("Limit", limit.toString())
            addQueryParameter("Fields", "Overview,MediaSources,RunTimeTicks,UserData")
        }
        return getJson<ItemsResponse>(url, token = session.accessToken).items
    }

    suspend fun getAudioLyrics(session: KinoSession, itemId: String): LyricDto? = runCatching {
        getJson<LyricDto>(
            buildUrl(session.serverUrl, "Audio/$itemId/Lyrics"),
            token = session.accessToken
        )
    }.getOrNull()

    suspend fun getLiveTvChannels(session: KinoSession, limit: Int = 100): List<BaseItemDto> {
        val url = buildUrl(session.serverUrl, "LiveTv/Channels") {
            addQueryParameter("UserId", session.userId)
            addQueryParameter("Limit", limit.toString())
            addQueryParameter("EnableUserData", "true")
            addQueryParameter("AddCurrentProgram", "true")
            addQueryParameter("Fields", "Overview,ChannelInfo")
        }
        return getJson<ItemsResponse>(url, token = session.accessToken).items
    }

    suspend fun getLiveTvPrograms(
        session: KinoSession,
        channelIds: List<String>,
        minEndDateIso: String,
        maxStartDateIso: String
    ): List<BaseItemDto> {
        if (channelIds.isEmpty()) return emptyList()
        val url = buildUrl(session.serverUrl, "LiveTv/Programs")
        return postJson<LiveTvProgramsRequest, ItemsResponse>(
            url = url,
            body = LiveTvProgramsRequest(
                channelIds = channelIds,
                userId = session.userId,
                minEndDate = minEndDateIso,
                maxStartDate = maxStartDateIso
            ),
            token = session.accessToken
        ).items
    }

    suspend fun getLiveTvRecordings(session: KinoSession, limit: Int = 40): List<BaseItemDto> {
        val url = buildUrl(session.serverUrl, "LiveTv/Recordings") {
            addQueryParameter("UserId", session.userId)
            addQueryParameter("Limit", limit.toString())
            addQueryParameter("Fields", "Overview,RunTimeTicks,UserData")
        }
        return getJson<ItemsResponse>(url, token = session.accessToken).items
    }

    // endregion

    // region URL Builders (Images, Streams, Subtitles, Downloads)

    fun imageUrl(
        session: KinoSession,
        itemId: String,
        imageType: String = "Primary",
        tag: String? = null,
        maxWidth: Int = 600,
        quality: Int = 90
    ): String {
        if (session.isDemo) return ""
        return buildUrl(session.serverUrl, "Items/$itemId/Images/$imageType") {
            addQueryParameter("maxWidth", maxWidth.toString())
            addQueryParameter("quality", quality.toString())
            tag?.takeIf { it.isNotBlank() }?.let { addQueryParameter("tag", it) }
        }.toString()
    }

    fun directVideoUrl(
        session: KinoSession,
        itemId: String,
        mediaSourceId: String
    ): String = buildUrl(session.serverUrl, "Videos/$itemId/stream") {
        addQueryParameter("static", "true")
        addQueryParameter("mediaSourceId", mediaSourceId)
        addQueryParameter("api_key", session.accessToken)
    }.toString()

    fun directAudioUrl(
        session: KinoSession,
        itemId: String
    ): String = buildUrl(session.serverUrl, "Audio/$itemId/universal") {
        addQueryParameter("userId", session.userId)
        addQueryParameter("deviceId", deviceId)
        addQueryParameter("container", "opus,webm|opus,mp3,aac,m4a|aac,flac,wav,ogg")
        addQueryParameter("transcodingContainer", "ts")
        addQueryParameter("transcodingProtocol", "hls")
        addQueryParameter("audioCodec", "aac")
        addQueryParameter("api_key", session.accessToken)
    }.toString()

    fun subtitleUrl(
        session: KinoSession,
        itemId: String,
        mediaSourceId: String,
        streamIndex: Int,
        format: String = "vtt"
    ): String = buildUrl(
        session.serverUrl,
        "Videos/$itemId/$mediaSourceId/Subtitles/$streamIndex/0/Stream.$format"
    ) {
        addQueryParameter("api_key", session.accessToken)
    }.toString()

    fun downloadItemUrl(session: KinoSession, itemId: String): String =
        buildUrl(session.serverUrl, "Items/$itemId/Download") {
            addQueryParameter("api_key", session.accessToken)
        }.toString()

    // endregion

    // region HTTP Plumbing

    fun authHeader(token: String?): String = JellyfinAuthHeader.build(
        deviceName = deviceName,
        deviceId = deviceId,
        version = appVersion,
        accessToken = token
    )

    private fun buildUrl(
        baseUrl: String,
        relativePath: String,
        configure: HttpUrl.Builder.() -> Unit = {}
    ): HttpUrl {
        val resolved = ServerUrlNormalizer.resolvePath(baseUrl, relativePath)
        return resolved.toHttpUrl().newBuilder().apply(configure).build()
    }

    private suspend inline fun <reified T> getJson(url: HttpUrl, token: String?): T {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", authHeader(token))
            .header("Accept", "application/json")
            .get()
            .build()
        val body = executeString(request)
        return json.decodeFromString(body)
    }

    private suspend inline fun <reified Req, reified Res> postJson(
        url: HttpUrl,
        body: Req,
        token: String?
    ): Res {
        val payload = json.encodeToString(body).toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", authHeader(token))
            .header("Accept", "application/json")
            .post(payload)
            .build()
        val text = executeString(request)
        return json.decodeFromString(text)
    }

    private suspend inline fun <reified T> postEmptyForJson(url: HttpUrl, token: String?): T {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", authHeader(token))
            .header("Accept", "application/json")
            .post("".toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val text = executeString(request)
        return json.decodeFromString(text)
    }

    private suspend inline fun <reified Req> postJsonNoResponse(
        url: HttpUrl,
        body: Req,
        token: String?
    ) {
        val payload = json.encodeToString(body).toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(url)
            .header("Authorization", authHeader(token))
            .post(payload)
            .build()
        executeEmpty(request)
    }

    private suspend fun executeString(request: Request): String = withContext(Dispatchers.IO) {
        httpClient.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw JellyfinApiException(response.code, raw.take(300).ifBlank { response.message })
            }
            raw
        }
    }

    private suspend fun executeEmpty(request: Request) = withContext(Dispatchers.IO) {
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val raw = response.body?.string().orEmpty()
                throw JellyfinApiException(response.code, raw.take(300).ifBlank { response.message })
            }
        }
    }

    // endregion
}
