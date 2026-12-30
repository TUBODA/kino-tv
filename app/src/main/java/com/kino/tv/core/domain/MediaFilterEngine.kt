package com.kino.tv.core.domain

import com.kino.tv.core.network.ItemsQuery
import com.kino.tv.core.network.model.BaseItemDto
import kotlinx.serialization.Serializable

@Serializable
enum class SortField(
    val label: String,
    val apiValue: String,
    val defaultAscending: Boolean
) {
    DATE_CREATED("Date d'ajout", "DateCreated", false),
    SORT_NAME("Titre", "SortName", true),
    COMMUNITY_RATING("Note spectateurs", "CommunityRating", false),
    CRITIC_RATING("Note critique", "CriticRating", false),
    PREMIERE_DATE("Date de sortie", "PremiereDate", false),
    RUNTIME("Durée", "Runtime", true),
    DATE_PLAYED("Dernière lecture", "DatePlayed", false),
    PLAY_COUNT("Plus vus", "PlayCount", false),
    RANDOM("Aléatoire", "Random", false)
}

@Serializable
enum class WatchStatusFilter(val label: String) {
    ALL("Tous"),
    UNPLAYED("Non vus"),
    IN_PROGRESS("En cours"),
    PLAYED("Déjà vus"),
    FAVORITES("Favoris")
}

@Serializable
enum class DurationBucket(val label: String, val minMinutes: Int?, val maxMinutes: Int?) {
    ANY("Toute durée", null, null),
    SHORT_UNDER_90M("< 1h30", null, 90),
    MEDIUM_90_TO_135M("1h30 – 2h15", 90, 135),
    LONG_OVER_135M("> 2h15", 135, null)
}

@Serializable
enum class QualityFacet(val label: String) {
    UHD_4K("4K UHD"),
    HDR_DOVI("HDR / DV"),
    DOLBY_VISION_ONLY("Dolby Vision"),
    ATMOS_SURROUND("Atmos / 5.1+"),
    HAS_SUBTITLES("Sous-titres")
}

@Serializable
enum class DecadeFilter(val label: String, val range: IntRange?) {
    ANY("Toutes époques", null),
    D_2020S("2020s", 2020..2029),
    D_2010S("2010s", 2010..2019),
    D_2000S("2000s", 2000..2009),
    D_1990S("90s", 1990..1999),
    CLASSIC_PRE_1990("Classiques < 1990", 1920..1989)
}

@Serializable
data class LibraryFilterState(
    val sortField: SortField = SortField.DATE_CREATED,
    val sortAscending: Boolean = false,
    val watchStatus: WatchStatusFilter = WatchStatusFilter.ALL,
    val genres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val years: Set<Int> = emptySet(),
    val decade: DecadeFilter = DecadeFilter.ANY,
    val qualityFacets: Set<QualityFacet> = emptySet(),
    val durationBucket: DurationBucket = DurationBucket.ANY,
    val audioLanguages: Set<String> = emptySet(),
    val subtitleLanguages: Set<String> = emptySet(),
    val minRating: Double? = null,
    val collapseBoxSets: Boolean = false,
    val startsWithLetter: String? = null
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (watchStatus != WatchStatusFilter.ALL) count++
            count += genres.size
            count += tags.size
            count += years.size
            if (decade != DecadeFilter.ANY) count++
            count += qualityFacets.size
            if (durationBucket != DurationBucket.ANY) count++
            count += audioLanguages.size
            count += subtitleLanguages.size
            if (minRating != null) count++
            if (collapseBoxSets) count++
            if (!startsWithLetter.isNullOrBlank()) count++
            return count
        }

    val needsClientRefinement: Boolean
        get() = QualityFacet.HDR_DOVI in qualityFacets ||
            QualityFacet.DOLBY_VISION_ONLY in qualityFacets ||
            QualityFacet.ATMOS_SURROUND in qualityFacets ||
            durationBucket != DurationBucket.ANY ||
            audioLanguages.isNotEmpty() ||
            subtitleLanguages.isNotEmpty()
}

@Serializable
data class SavedLibraryView(
    val id: String,
    val libraryId: String,
    val label: String,
    val state: LibraryFilterState
)

data class SmartPreset(
    val id: String,
    val label: String,
    val state: LibraryFilterState
)

data class TechBadge(
    val label: String,
    val isAccent: Boolean = false
)

/**
 * Hybrid server + client sorting and faceting engine for Kino's 2.0 Library Explorer.
 * Translates high-level filter states into canonical Jellyfin `/Items` queries and applies
 * deterministic client-side MediaStream refinement (HDR/DV, Atmos, audio/sub languages, runtime).
 */
object MediaFilterEngine {

    private val LANGUAGE_ALIASES: Map<String, Set<String>> = mapOf(
        "fr" to setOf("fr", "fre", "fra", "french", "français", "vff", "vfq", "vf"),
        "en" to setOf("en", "eng", "english", "anglais", "vo"),
        "ja" to setOf("ja", "jpn", "japanese", "japonais"),
        "es" to setOf("es", "spa", "spanish", "espagnol"),
        "de" to setOf("de", "ger", "deu", "german", "allemand"),
        "it" to setOf("it", "ita", "italian", "italien"),
        "ko" to setOf("ko", "kor", "korean", "coréen")
    )

    fun presetsForCollection(collectionType: String?): List<SmartPreset> {
        val type = collectionType?.lowercase().orEmpty()
        return when (type) {
            "music" -> listOf(
                SmartPreset("all", "Tout", LibraryFilterState(SortField.SORT_NAME, true)),
                SmartPreset("recent", "Ajouts récents", LibraryFilterState(SortField.DATE_CREATED, false)),
                SmartPreset("favorites", "Favoris", LibraryFilterState(SortField.SORT_NAME, true, watchStatus = WatchStatusFilter.FAVORITES)),
                SmartPreset("most_played", "Plus écoutés", LibraryFilterState(SortField.PLAY_COUNT, false)),
                SmartPreset("random", "Découverte", LibraryFilterState(SortField.RANDOM, false))
            )
            "photos", "homevideos" -> listOf(
                SmartPreset("recent", "Plus récentes", LibraryFilterState(SortField.PREMIERE_DATE, false)),
                SmartPreset("oldest", "Chronologique", LibraryFilterState(SortField.PREMIERE_DATE, true)),
                SmartPreset("favorites", "Favoris", LibraryFilterState(SortField.PREMIERE_DATE, false, watchStatus = WatchStatusFilter.FAVORITES))
            )
            "books" -> listOf(
                SmartPreset("all", "Tout", LibraryFilterState(SortField.SORT_NAME, true)),
                SmartPreset("recent", "Récents", LibraryFilterState(SortField.DATE_CREATED, false)),
                SmartPreset("unread", "Non lus", LibraryFilterState(SortField.DATE_CREATED, false, watchStatus = WatchStatusFilter.UNPLAYED)),
                SmartPreset("favorites", "Favoris", LibraryFilterState(SortField.SORT_NAME, true, watchStatus = WatchStatusFilter.FAVORITES))
            )
            else -> listOf(
                SmartPreset("all", "Tout", LibraryFilterState(SortField.DATE_CREATED, false)),
                SmartPreset("unplayed", "Non vus", LibraryFilterState(SortField.DATE_CREATED, false, watchStatus = WatchStatusFilter.UNPLAYED)),
                SmartPreset("uhd_hdr", "4K · HDR", LibraryFilterState(SortField.COMMUNITY_RATING, false, qualityFacets = setOf(QualityFacet.UHD_4K, QualityFacet.HDR_DOVI))),
                SmartPreset("top_rated", "Mieux notés", LibraryFilterState(SortField.COMMUNITY_RATING, false, minRating = 7.5)),
                SmartPreset("short", "Courts < 1h30", LibraryFilterState(SortField.COMMUNITY_RATING, false, durationBucket = DurationBucket.SHORT_UNDER_90M)),
                SmartPreset("favorites", "Favoris", LibraryFilterState(SortField.DATE_CREATED, false, watchStatus = WatchStatusFilter.FAVORITES))
            )
        }
    }

    fun itemTypesForCollection(collectionType: String?): List<String> =
        when (collectionType?.lowercase()) {
            "movies" -> listOf("Movie")
            "tvshows" -> listOf("Series")
            "music" -> listOf("MusicAlbum")
            "photos" -> listOf("Photo", "PhotoAlbum")
            "homevideos" -> listOf("Video", "Photo")
            "books" -> listOf("Book")
            "boxsets" -> listOf("BoxSet")
            "playlists" -> listOf("Playlist")
            else -> listOf("Movie", "Series", "Video", "MusicAlbum", "Book", "Photo")
        }

    fun toItemsQuery(
        libraryId: String?,
        collectionType: String?,
        state: LibraryFilterState,
        startIndex: Int = 0,
        limit: Int = 80
    ): ItemsQuery {
        val filters = mutableListOf<String>()
        when (state.watchStatus) {
            WatchStatusFilter.ALL -> Unit
            WatchStatusFilter.UNPLAYED -> filters += "IsUnplayed"
            WatchStatusFilter.IN_PROGRESS -> filters += "IsResumable"
            WatchStatusFilter.PLAYED -> filters += "IsPlayed"
            WatchStatusFilter.FAVORITES -> filters += "IsFavorite"
        }

        val resolvedYears = LinkedHashSet<Int>()
        resolvedYears.addAll(state.years)
        state.decade.range?.let { resolvedYears.addAll(it) }

        val sortByList = buildList {
            add(state.sortField.apiValue)
            if (state.sortField != SortField.SORT_NAME && state.sortField != SortField.RANDOM) {
                add("SortName")
            }
        }

        // Fetch a slightly larger server batch when client-side technical refinement is active
        val effectiveLimit = if (state.needsClientRefinement) maxOf(limit, 160) else limit

        return ItemsQuery(
            parentId = libraryId,
            includeItemTypes = itemTypesForCollection(collectionType),
            recursive = true,
            startIndex = startIndex,
            limit = effectiveLimit,
            sortBy = sortByList,
            sortOrder = if (state.sortAscending) "Ascending" else "Descending",
            filters = filters,
            genres = state.genres.sorted(),
            years = resolvedYears.sorted(),
            tags = state.tags.sorted(),
            is4K = if (QualityFacet.UHD_4K in state.qualityFacets) true else null,
            hasSubtitles = if (QualityFacet.HAS_SUBTITLES in state.qualityFacets) true else null,
            minCommunityRating = state.minRating,
            nameStartsWith = state.startsWithLetter,
            collapseBoxSetItems = if (state.collapseBoxSets) true else null
        )
    }

    fun applyClientRefinement(
        items: List<BaseItemDto>,
        state: LibraryFilterState
    ): List<BaseItemDto> {
        val seen = HashSet<String>(items.size)
        return items.asSequence()
            .filter { item -> item.id.isNotBlank() && seen.add(item.id) }
            .filter { item -> matchesWatchStatus(item, state.watchStatus) }
            .filter { item -> matchesGenres(item, state.genres) }
            .filter { item -> matchesYearsAndDecade(item, state.years, state.decade) }
            .filter { item -> matchesMinRating(item, state.minRating) }
            .filter { item -> matchesQualityFacets(item, state.qualityFacets) }
            .filter { item -> matchesDuration(item, state.durationBucket) }
            .filter { item -> matchesAudioLanguages(item, state.audioLanguages) }
            .filter { item -> matchesSubtitleLanguages(item, state.subtitleLanguages) }
            .filter { item -> matchesLetter(item, state.startsWithLetter) }
            .toList()
    }

    fun sortClientItems(items: List<BaseItemDto>, state: LibraryFilterState): List<BaseItemDto> {
        if (state.sortField == SortField.RANDOM) return items.shuffled()
        val comparator: Comparator<BaseItemDto> = when (state.sortField) {
            SortField.SORT_NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.sortName ?: it.name }
            SortField.DATE_CREATED -> compareBy<BaseItemDto> { it.dateCreated.orEmpty() }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.COMMUNITY_RATING -> compareBy<BaseItemDto> { it.communityRating ?: -1.0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.CRITIC_RATING -> compareBy<BaseItemDto> { it.criticRating ?: -1.0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.PREMIERE_DATE -> compareBy<BaseItemDto> { it.productionYear ?: 0 }
                .thenBy { it.premiereDate.orEmpty() }
            SortField.RUNTIME -> compareBy<BaseItemDto> { it.runTimeTicks ?: Long.MAX_VALUE }
            SortField.DATE_PLAYED -> compareBy<BaseItemDto> { it.userData?.lastPlayedDate.orEmpty() }
            SortField.PLAY_COUNT -> compareBy<BaseItemDto> { it.userData?.playCount ?: 0 }
            SortField.RANDOM -> compareBy { it.id }
        }
        return if (state.sortAscending) items.sortedWith(comparator) else items.sortedWith(comparator.reversed())
    }

    fun extractTechSpecs(item: BaseItemDto): List<TechBadge> {
        val badges = mutableListOf<TechBadge>()
        val video = item.primaryVideoStream
        if (video != null) {
            when {
                video.is4K -> badges += TechBadge("4K", isAccent = true)
                (video.height ?: 0) >= 1000 || item.isHd == true -> badges += TechBadge("1080P")
                (video.height ?: 0) >= 700 -> badges += TechBadge("720P")
            }
            when {
                video.isDolbyVision -> badges += TechBadge("DV", isAccent = true)
                video.isHdrOrDolbyVision -> badges += TechBadge("HDR10", isAccent = true)
            }
            video.codec?.uppercase()?.let { codec ->
                val clean = when (codec) {
                    "HEVC", "H265" -> "HEVC"
                    "H264", "AVC" -> "H.264"
                    "AV1" -> "AV1"
                    else -> codec
                }
                badges += TechBadge(clean)
            }
        }
        val audio = item.audioStreams.firstOrNull { it.isDefault } ?: item.audioStreams.firstOrNull()
        if (audio != null) {
            val titleText = "${audio.displayTitle.orEmpty()} ${audio.profile.orEmpty()}"
            when {
                titleText.contains("Atmos", ignoreCase = true) -> badges += TechBadge("ATMOS", isAccent = true)
                audio.codec.equals("truehd", true) -> badges += TechBadge("TRUEHD")
                audio.codec.equals("dts", true) -> badges += TechBadge("DTS")
                (audio.channels ?: 0) >= 6 -> badges += TechBadge("5.1")
                (audio.channels ?: 0) == 2 -> badges += TechBadge("2.0")
            }
        }
        val langs = item.audioStreams
            .mapNotNull { canonicalLanguageCode(it.language) }
            .distinct()
            .take(3)
        if (langs.isNotEmpty()) {
            badges += TechBadge(langs.joinToString("/") { it.uppercase() })
        }
        return badges
    }

    internal fun canonicalLanguageCode(raw: String?): String? {
        val norm = raw?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        for ((canonical, aliases) in LANGUAGE_ALIASES) {
            if (norm in aliases) return canonical
        }
        return norm.take(2)
    }

    private fun matchesWatchStatus(item: BaseItemDto, status: WatchStatusFilter): Boolean =
        when (status) {
            WatchStatusFilter.ALL -> true
            WatchStatusFilter.UNPLAYED -> item.userData?.played != true
            WatchStatusFilter.IN_PROGRESS -> (item.userData?.playbackPositionTicks ?: 0L) > 0L
            WatchStatusFilter.PLAYED -> item.userData?.played == true
            WatchStatusFilter.FAVORITES -> item.userData?.isFavorite == true
        }

    private fun matchesGenres(item: BaseItemDto, genres: Set<String>): Boolean {
        if (genres.isEmpty()) return true
        val itemGenres = item.genres.map { it.lowercase() }.toSet()
        return genres.any { it.lowercase() in itemGenres }
    }

    private fun matchesYearsAndDecade(item: BaseItemDto, years: Set<Int>, decade: DecadeFilter): Boolean {
        if (years.isEmpty() && decade == DecadeFilter.ANY) return true
        val year = item.productionYear ?: return false
        val matchesExplicit = years.isNotEmpty() && year in years
        val matchesDecade = decade.range != null && year in decade.range
        return matchesExplicit || matchesDecade
    }

    private fun matchesMinRating(item: BaseItemDto, minRating: Double?): Boolean {
        if (minRating == null) return true
        return (item.communityRating ?: 0.0) >= minRating
    }

    private fun matchesQualityFacets(item: BaseItemDto, facets: Set<QualityFacet>): Boolean {
        if (facets.isEmpty()) return true
        val video = item.primaryVideoStream
        for (facet in facets) {
            val ok = when (facet) {
                QualityFacet.UHD_4K -> video?.is4K == true || (item.width ?: 0) >= 3800
                QualityFacet.HDR_DOVI -> video?.isHdrOrDolbyVision == true
                QualityFacet.DOLBY_VISION_ONLY -> video?.isDolbyVision == true
                QualityFacet.ATMOS_SURROUND -> item.audioStreams.any { it.isAtmosOrSurround }
                QualityFacet.HAS_SUBTITLES -> item.hasSubtitles == true || item.subtitleStreams.isNotEmpty()
            }
            if (!ok) return false
        }
        return true
    }

    private fun matchesDuration(item: BaseItemDto, bucket: DurationBucket): Boolean {
        if (bucket == DurationBucket.ANY) return true
        val ticks = item.runTimeTicks ?: return false
        val minutes = TicksConverter.ticksToMinutes(ticks)
        if (bucket.minMinutes != null && minutes < bucket.minMinutes) return false
        if (bucket.maxMinutes != null && minutes > bucket.maxMinutes) return false
        return true
    }

    private fun matchesAudioLanguages(item: BaseItemDto, requested: Set<String>): Boolean {
        if (requested.isEmpty()) return true
        val available = item.audioStreams.mapNotNull { canonicalLanguageCode(it.language) }.toSet()
        return requested.any { req -> canonicalLanguageCode(req) in available }
    }

    private fun matchesSubtitleLanguages(item: BaseItemDto, requested: Set<String>): Boolean {
        if (requested.isEmpty()) return true
        val available = item.subtitleStreams.mapNotNull { canonicalLanguageCode(it.language) }.toSet()
        return requested.any { req -> canonicalLanguageCode(req) in available }
    }

    private fun matchesLetter(item: BaseItemDto, letter: String?): Boolean {
        if (letter.isNullOrBlank()) return true
        val target = (item.sortName ?: item.name).trim()
        if (target.isEmpty()) return false
        return if (letter == "#") {
            !target.first().isLetter()
        } else {
            target.first().equals(letter.first(), ignoreCase = true)
        }
    }
}
