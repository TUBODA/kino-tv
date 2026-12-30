package com.kino.tv.core.data

import com.kino.tv.core.domain.AndroidTvDeviceProfile
import com.kino.tv.core.domain.LibraryFilterState
import com.kino.tv.core.domain.MediaFilterEngine
import com.kino.tv.core.domain.PlaybackUrlResolver
import com.kino.tv.core.domain.ResolvedPlayback
import com.kino.tv.core.network.ItemsQuery
import com.kino.tv.core.network.JellyfinApiClient
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.core.network.model.Filters2Response
import com.kino.tv.core.network.model.LyricDto
import com.kino.tv.core.network.model.MediaSegmentDto
import com.kino.tv.core.network.model.PlaybackProgressInfo
import com.kino.tv.core.network.model.PlaybackStartInfo
import com.kino.tv.core.network.model.PlaybackStopInfo
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import java.time.temporal.ChronoUnit

data class HomeFeedData(
    val libraries: List<BaseItemDto>,
    val heroItems: List<BaseItemDto>,
    val resumeItems: List<BaseItemDto>,
    val nextUpItems: List<BaseItemDto>,
    val latestByLibrary: List<LibraryShelf>
)

data class LibraryShelf(
    val library: BaseItemDto,
    val items: List<BaseItemDto>
)

data class LibraryPageResult(
    val items: List<BaseItemDto>,
    val totalCount: Int,
    val hasMore: Boolean
)

data class DetailBundle(
    val item: BaseItemDto,
    val seasons: List<BaseItemDto> = emptyList(),
    val episodesBySeason: Map<String, List<BaseItemDto>> = emptyMap(),
    val tracks: List<BaseItemDto> = emptyList(),
    val similar: List<BaseItemDto> = emptyList(),
    val segments: List<MediaSegmentDto> = emptyList()
)

data class LiveTvGuideData(
    val channels: List<BaseItemDto>,
    val programsByChannel: Map<String, List<BaseItemDto>>,
    val recordings: List<BaseItemDto>
)

/**
 * Unified repository bridging live Jellyfin servers and the built-in offline Demo catalog.
 */
class MediaRepository(
    val apiClient: JellyfinApiClient,
    private val demoCatalog: DemoMediaCatalog = DemoMediaCatalog()
) {

    suspend fun getLibraries(session: KinoSession): List<BaseItemDto> {
        if (session.isDemo) return demoCatalog.libraries
        return apiClient.getUserViews(session)
    }

    suspend fun loadHomeFeed(session: KinoSession): HomeFeedData {
        if (session.isDemo) return demoCatalog.homeFeed()
        return coroutineScope {
            val librariesDef = async { apiClient.getUserViews(session) }
            val resumeDef = async { runCatching { apiClient.getResumeItems(session, 16) }.getOrDefault(emptyList()) }
            val nextUpDef = async { runCatching { apiClient.getNextUp(session, 16) }.getOrDefault(emptyList()) }

            val libraries = librariesDef.await()
            val resume = resumeDef.await()
            val nextUp = nextUpDef.await()

            val mediaLibraries = libraries.filter {
                val ct = it.collectionType?.lowercase()
                ct != "livetv" && ct != "playlists"
            }.take(6)

            val shelves = mediaLibraries.map { lib ->
                async {
                    val latest = runCatching {
                        apiClient.getLatestItems(session, lib.id, 18)
                    }.getOrDefault(emptyList())
                    LibraryShelf(lib, latest)
                }
            }.map { it.await() }.filter { it.items.isNotEmpty() }

            // Hero stage: mix top Resume + top Rated recent Movies/Series with Backdrops
            val heroCandidates = buildList {
                addAll(resume.take(3))
                shelves.forEach { shelf ->
                    if (shelf.library.collectionType in listOf("movies", "tvshows", null)) {
                        addAll(shelf.items.take(4))
                    }
                }
            }.distinctBy { it.id }.take(7)

            HomeFeedData(
                libraries = libraries,
                heroItems = heroCandidates,
                resumeItems = resume,
                nextUpItems = nextUp,
                latestByLibrary = shelves
            )
        }
    }

    suspend fun loadLibraryFilters(session: KinoSession, libraryId: String?): Filters2Response {
        if (session.isDemo) return demoCatalog.filtersFor(libraryId)
        return runCatching { apiClient.getLibraryFilters(session, libraryId) }
            .getOrDefault(Filters2Response())
    }

    suspend fun queryLibrary(
        session: KinoSession,
        libraryId: String?,
        collectionType: String?,
        filterState: LibraryFilterState,
        startIndex: Int = 0,
        limit: Int = 80
    ): LibraryPageResult {
        if (session.isDemo) {
            return demoCatalog.queryLibrary(libraryId, collectionType, filterState)
        }
        val query = MediaFilterEngine.toItemsQuery(
            libraryId = libraryId,
            collectionType = collectionType,
            state = filterState,
            startIndex = startIndex,
            limit = limit
        )
        val response = apiClient.getItems(session, query)
        val refined = if (filterState.needsClientRefinement) {
            MediaFilterEngine.applyClientRefinement(response.items, filterState)
        } else {
            response.items
        }
        val reachedEnd = response.startIndex + response.items.size >= response.totalRecordCount
        return LibraryPageResult(
            items = refined,
            totalCount = if (filterState.needsClientRefinement) refined.size else response.totalRecordCount,
            hasMore = !reachedEnd && response.items.isNotEmpty()
        )
    }

    suspend fun loadItemDetail(session: KinoSession, itemId: String): DetailBundle {
        if (session.isDemo) return demoCatalog.detailFor(itemId)
        return coroutineScope {
            val item = apiClient.getItemDetail(session, itemId)
            val similarDef = async { runCatching { apiClient.getSimilarItems(session, itemId, 12) }.getOrDefault(emptyList()) }
            val segmentsDef = async { apiClient.getMediaSegments(session, itemId) }

            when (item.type) {
                "Series" -> {
                    val seasons = runCatching { apiClient.getSeasons(session, itemId) }.getOrDefault(emptyList())
                    val firstSeasonId = seasons.firstOrNull()?.id
                    val episodesMap = if (firstSeasonId != null) {
                        val eps = runCatching { apiClient.getEpisodes(session, itemId, firstSeasonId) }.getOrDefault(emptyList())
                        mapOf(firstSeasonId to eps)
                    } else {
                        emptyMap()
                    }
                    DetailBundle(
                        item = item,
                        seasons = seasons,
                        episodesBySeason = episodesMap,
                        similar = similarDef.await()
                    )
                }
                "MusicAlbum" -> {
                    val tracks = runCatching {
                        apiClient.getItems(
                            session,
                            ItemsQuery(
                                parentId = itemId,
                                includeItemTypes = listOf("Audio"),
                                sortBy = listOf("ParentIndexNumber", "IndexNumber", "SortName"),
                                sortOrder = "Ascending",
                                limit = 200
                            )
                        ).items
                    }.getOrDefault(emptyList())
                    DetailBundle(item = item, tracks = tracks, similar = similarDef.await())
                }
                "MusicArtist" -> {
                    val albums = runCatching {
                        apiClient.getItems(
                            session,
                            ItemsQuery(
                                includeItemTypes = listOf("MusicAlbum"),
                                personIds = listOf(itemId),
                                sortBy = listOf("PremiereDate", "SortName"),
                                sortOrder = "Descending",
                                limit = 100
                            )
                        ).items
                    }.getOrDefault(emptyList())
                    DetailBundle(item = item, similar = albums)
                }
                else -> DetailBundle(
                    item = item,
                    similar = similarDef.await(),
                    segments = segmentsDef.await()
                )
            }
        }
    }

    suspend fun loadSeasonEpisodes(
        session: KinoSession,
        seriesId: String,
        seasonId: String
    ): List<BaseItemDto> {
        if (session.isDemo) return demoCatalog.episodesForSeason(seriesId, seasonId)
        return apiClient.getEpisodes(session, seriesId, seasonId)
    }

    suspend fun loadItemsForPerson(session: KinoSession, personId: String): List<BaseItemDto> {
        if (session.isDemo) return demoCatalog.itemsForPerson(personId)
        return apiClient.getItems(
            session,
            ItemsQuery(
                personIds = listOf(personId),
                includeItemTypes = listOf("Movie", "Series"),
                sortBy = listOf("PremiereDate"),
                sortOrder = "Descending",
                limit = 40
            )
        ).items
    }

    suspend fun search(session: KinoSession, query: String): Map<String, List<BaseItemDto>> {
        if (query.isBlank()) return emptyMap()
        if (session.isDemo) return demoCatalog.search(query)
        val items = apiClient.getItems(
            session,
            ItemsQuery(
                searchTerm = query.trim(),
                includeItemTypes = listOf("Movie", "Series", "Episode", "MusicAlbum", "Audio", "Book", "Photo", "TvChannel"),
                sortBy = listOf("SortName"),
                sortOrder = "Ascending",
                limit = 60
            )
        ).items
        return items.groupBy { item ->
            when (item.type) {
                "Movie" -> "Films"
                "Series", "Episode" -> "Séries"
                "MusicAlbum", "Audio", "MusicArtist" -> "Musique"
                "Book" -> "Livres & BD"
                "Photo" -> "Photos"
                "TvChannel" -> "TV en direct"
                else -> "Autres"
            }
        }
    }

    suspend fun resolvePlayback(
        session: KinoSession,
        item: BaseItemDto,
        settings: PlayerSettings,
        preferredMediaSourceId: String? = null,
        preferredAudioIndex: Int? = null,
        preferredSubtitleIndex: Int? = null,
        forceTranscode: Boolean = false
    ): ResolvedPlayback? {
        if (session.isDemo) {
            return demoCatalog.resolveDemoPlayback(item)
        }
        val profile = AndroidTvDeviceProfile.build(
            maxBitrateMbps = settings.maxBitrateMbps,
            preferDirectPlay = settings.preferDirectPlay && !forceTranscode
        )
        val response = apiClient.getPlaybackInfo(
            session = session,
            itemId = item.id,
            deviceProfile = profile,
            mediaSourceId = preferredMediaSourceId,
            audioStreamIndex = preferredAudioIndex,
            subtitleStreamIndex = preferredSubtitleIndex,
            startTimeTicks = item.userData?.playbackPositionTicks,
            maxBitrate = settings.maxBitrateMbps * 1_000_000
        )
        return PlaybackUrlResolver.resolve(
            session = session,
            item = item,
            playbackInfo = response,
            apiClient = apiClient,
            preferredMediaSourceId = preferredMediaSourceId,
            preferredAudioIndex = preferredAudioIndex,
            preferredSubtitleIndex = preferredSubtitleIndex,
            forceTranscode = forceTranscode
        )
    }

    suspend fun getMediaSegments(session: KinoSession, itemId: String): List<MediaSegmentDto> {
        if (session.isDemo) return demoCatalog.segmentsFor(itemId)
        return apiClient.getMediaSegments(session, itemId)
    }

    suspend fun reportStart(session: KinoSession, info: PlaybackStartInfo) {
        if (!session.isDemo) apiClient.reportPlaybackStart(session, info)
    }

    suspend fun reportProgress(session: KinoSession, info: PlaybackProgressInfo) {
        if (!session.isDemo) apiClient.reportPlaybackProgress(session, info)
    }

    suspend fun reportStop(session: KinoSession, info: PlaybackStopInfo) {
        if (!session.isDemo) apiClient.reportPlaybackStopped(session, info)
    }

    suspend fun togglePlayed(session: KinoSession, item: BaseItemDto): Boolean {
        val next = !(item.userData?.played ?: false)
        if (session.isDemo) {
            demoCatalog.setPlayed(item.id, next)
        } else {
            apiClient.setPlayed(session, item.id, next)
        }
        return next
    }

    suspend fun toggleFavorite(session: KinoSession, item: BaseItemDto): Boolean {
        val next = !(item.userData?.isFavorite ?: false)
        if (session.isDemo) {
            demoCatalog.setFavorite(item.id, next)
        } else {
            apiClient.setFavorite(session, item.id, next)
        }
        return next
    }

    suspend fun getInstantMix(session: KinoSession, itemId: String): List<BaseItemDto> {
        if (session.isDemo) return demoCatalog.allTracks()
        return apiClient.getInstantMix(session, itemId)
    }

    suspend fun getLyrics(session: KinoSession, itemId: String): LyricDto? {
        if (session.isDemo) return demoCatalog.lyricsFor(itemId)
        return apiClient.getAudioLyrics(session, itemId)
    }

    suspend fun loadLiveTvGuide(session: KinoSession): LiveTvGuideData {
        if (session.isDemo) return demoCatalog.liveTvGuide()
        return coroutineScope {
            val channelsDef = async { runCatching { apiClient.getLiveTvChannels(session) }.getOrDefault(emptyList()) }
            val recordingsDef = async { runCatching { apiClient.getLiveTvRecordings(session) }.getOrDefault(emptyList()) }
            val channels = channelsDef.await()
            val now = Instant.now()
            val programs = if (channels.isNotEmpty()) {
                runCatching {
                    apiClient.getLiveTvPrograms(
                        session = session,
                        channelIds = channels.take(50).map { it.id },
                        minEndDateIso = now.minus(15, ChronoUnit.MINUTES).toString(),
                        maxStartDateIso = now.plus(6, ChronoUnit.HOURS).toString()
                    )
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            LiveTvGuideData(
                channels = channels,
                programsByChannel = programs.groupBy { it.channelId.orEmpty() },
                recordings = recordingsDef.await()
            )
        }
    }

    fun resolveImageUrl(
        session: KinoSession,
        item: BaseItemDto,
        imageType: String = "Primary",
        maxWidth: Int = 600
    ): String {
        if (session.isDemo) return ""
        return when (imageType) {
            "Backdrop" -> {
                val ownTag = item.backdropImageTags.firstOrNull()
                if (ownTag != null) {
                    apiClient.imageUrl(session, item.id, "Backdrop", ownTag, maxWidth)
                } else if (!item.parentBackdropItemId.isNullOrBlank()) {
                    apiClient.imageUrl(
                        session,
                        item.parentBackdropItemId,
                        "Backdrop",
                        item.parentBackdropImageTags.firstOrNull(),
                        maxWidth
                    )
                } else {
                    apiClient.imageUrl(session, item.id, "Primary", item.imageTags["Primary"], maxWidth)
                }
            }
            "Logo" -> {
                val ownTag = item.imageTags["Logo"]
                when {
                    ownTag != null -> apiClient.imageUrl(session, item.id, "Logo", ownTag, maxWidth)
                    !item.parentLogoItemId.isNullOrBlank() -> apiClient.imageUrl(
                        session,
                        item.parentLogoItemId,
                        "Logo",
                        item.parentLogoImageTag,
                        maxWidth
                    )
                    else -> ""
                }
            }
            else -> {
                val tag = item.imageTags[imageType]
                if (tag != null || imageType == "Primary") {
                    apiClient.imageUrl(session, item.id, imageType, tag, maxWidth)
                } else {
                    ""
                }
            }
        }
    }
}
