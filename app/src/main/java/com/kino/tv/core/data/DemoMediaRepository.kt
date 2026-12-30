package com.kino.tv.core.data

import com.kino.tv.core.domain.LibraryFilterState
import com.kino.tv.core.domain.MediaFilterEngine
import com.kino.tv.core.domain.PlayMethod
import com.kino.tv.core.domain.ResolvedPlayback
import com.kino.tv.core.domain.TicksConverter
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.core.network.model.BaseItemPerson
import com.kino.tv.core.network.model.ChapterInfo
import com.kino.tv.core.network.model.Filters2Response
import com.kino.tv.core.network.model.LiveTvProgramSummary
import com.kino.tv.core.network.model.LyricDto
import com.kino.tv.core.network.model.LyricLineDto
import com.kino.tv.core.network.model.MediaSegmentDto
import com.kino.tv.core.network.model.MediaSourceInfo
import com.kino.tv.core.network.model.MediaStream
import com.kino.tv.core.network.model.NameGuidPair
import com.kino.tv.core.network.model.UserItemDataDto
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Curated offline Demo catalog covering all 6 Jellyfin media types (Movies, Series, Music,
 * Photos, Books, Live TV) so users can experience Kino's 10-foot UI, sorting engine, and D-pad
 * navigation immediately before connecting a live Jellyfin server.
 */
class DemoMediaCatalog {

    companion object {
        val DEMO_SESSION = KinoSession(
            serverId = "demo-local",
            serverName = "Salle de Projection (Démo)",
            serverUrl = "http://localhost:8096",
            userId = "demo-user",
            username = "Cinéphile",
            accessToken = "demo-token",
            isDemo = true
        )
    }

    val libraries: List<BaseItemDto> = listOf(
        BaseItemDto(id = "lib-movies", name = "Films", type = "CollectionFolder", collectionType = "movies"),
        BaseItemDto(id = "lib-series", name = "Séries", type = "CollectionFolder", collectionType = "tvshows"),
        BaseItemDto(id = "lib-music", name = "Musique", type = "CollectionFolder", collectionType = "music"),
        BaseItemDto(id = "lib-photos", name = "Photos", type = "CollectionFolder", collectionType = "photos"),
        BaseItemDto(id = "lib-books", name = "Livres & BD", type = "CollectionFolder", collectionType = "books"),
        BaseItemDto(id = "lib-livetv", name = "TV en direct", type = "CollectionFolder", collectionType = "livetv")
    )

    private val playedOverrides = mutableMapOf<String, Boolean>()
    private val favoriteOverrides = mutableMapOf<String, Boolean>()

    private fun movieStreams(
        width: Int,
        height: Int,
        codec: String,
        rangeType: String,
        audioCodec: String,
        channels: Int,
        audioTitle: String,
        langs: List<String>,
        subs: List<String>
    ): List<MediaStream> = buildList {
        add(
            MediaStream(
                index = 0,
                type = "Video",
                codec = codec,
                width = width,
                height = height,
                videoRange = if (rangeType == "SDR") "SDR" else "HDR",
                videoRangeType = rangeType,
                averageFrameRate = 23.976f
            )
        )
        langs.forEachIndexed { idx, lang ->
            add(
                MediaStream(
                    index = idx + 1,
                    type = "Audio",
                    codec = audioCodec,
                    language = lang,
                    channels = channels,
                    displayTitle = "$audioTitle (${lang.uppercase()})",
                    isDefault = idx == 0
                )
            )
        }
        subs.forEachIndexed { idx, lang ->
            add(
                MediaStream(
                    index = langs.size + idx + 1,
                    type = "Subtitle",
                    codec = "subrip",
                    language = lang,
                    displayTitle = "Sous-titres ${lang.uppercase()}",
                    isDefault = idx == 0
                )
            )
        }
    }

    private val baseMovies: List<BaseItemDto> = listOf(
        BaseItemDto(
            id = "mov-blade",
            name = "Blade Runner 2049",
            sortName = "Blade Runner 2049",
            type = "Movie",
            mediaType = "Video",
            overview = "En 2049, la société est fragilisée par les nombreuses tensions entre les humains et leurs esclaves créés par bioingénierie. L'officier K déterre un secret longtemps enfoui capable de plonger ce qu'il reste du monde dans le chaos.",
            taglines = listOf("Plus humain que l'humain."),
            genres = listOf("Science-Fiction", "Drame", "Thriller"),
            studios = listOf(NameGuidPair("st-1", "Alcon Entertainment")),
            productionYear = 2017,
            dateCreated = "2026-12-20T18:00:00Z",
            officialRating = "12+",
            communityRating = 8.1,
            criticRating = 88.0,
            runTimeTicks = TicksConverter.msToTicks(164L * 60_000L),
            isHd = true,
            hasSubtitles = true,
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L45N9T0f00-V00NH~BIV00%2^*Rj")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(playbackPositionTicks = TicksConverter.msToTicks(78L * 60_000L), isFavorite = true),
            mediaStreams = movieStreams(3840, 2160, "hevc", "DOVI", "truehd", 8, "TrueHD Atmos 7.1", listOf("en", "fr"), listOf("fr", "en")),
            chapters = listOf(
                ChapterInfo(0L, "Prologue · Ferme de Sapper"),
                ChapterInfo(TicksConverter.msToTicks(24L * 60_000L), "Los Angeles 2049"),
                ChapterInfo(TicksConverter.msToTicks(78L * 60_000L), "Les archives Wallace"),
                ChapterInfo(TicksConverter.msToTicks(126L * 60_000L), "Las Vegas")
            ),
            people = listOf(
                BaseItemPerson("p-villeneuve", "Denis Villeneuve", "Réalisateur", "Director"),
                BaseItemPerson("p-gosling", "Ryan Gosling", "K", "Actor"),
                BaseItemPerson("p-ford", "Harrison Ford", "Rick Deckard", "Actor"),
                BaseItemPerson("p-dearmas", "Ana de Armas", "Joi", "Actor")
            )
        ),
        BaseItemDto(
            id = "mov-dune2",
            name = "Dune : Deuxième Partie",
            sortName = "Dune 2",
            type = "Movie",
            mediaType = "Video",
            overview = "Paul Atréides s'unit à Chani et aux Fremen tout en préparant sa revanche contre les conspirateurs qui ont détruit sa famille. Confronté à un choix entre l'amour de sa vie et le destin de l'univers.",
            genres = listOf("Science-Fiction", "Aventure", "Drame"),
            productionYear = 2024,
            dateCreated = "2026-12-28T20:15:00Z",
            officialRating = "12+",
            communityRating = 8.6,
            criticRating = 92.0,
            runTimeTicks = TicksConverter.msToTicks(166L * 60_000L),
            isHd = true,
            hasSubtitles = true,
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L88o:i0e0M~B00R*9Z-:00xuxuRP")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(played = false, isFavorite = true),
            mediaStreams = movieStreams(3840, 2160, "hevc", "DOVI", "truehd", 8, "TrueHD Atmos 7.1", listOf("fr", "en"), listOf("fr", "en")),
            people = listOf(
                BaseItemPerson("p-villeneuve", "Denis Villeneuve", "Réalisateur", "Director"),
                BaseItemPerson("p-chalamet", "Timothée Chalamet", "Paul Atréides", "Actor"),
                BaseItemPerson("p-zendaya", "Zendaya", "Chani", "Actor")
            )
        ),
        BaseItemDto(
            id = "mov-portrait",
            name = "Portrait de la jeune fille en feu",
            sortName = "Portrait de la jeune fille en feu",
            type = "Movie",
            mediaType = "Video",
            overview = "1770. Marianne est peintre et doit réaliser le portrait de mariage d'Héloïse, une jeune femme qui vient de quitter le couvent. Marianne doit la peindre sans son accord, l'observant le jour pour la peindre en secret la nuit.",
            genres = listOf("Drame", "Romance", "Historique"),
            productionYear = 2019,
            dateCreated = "2026-12-12T12:00:00Z",
            officialRating = "Tout public",
            communityRating = 8.3,
            criticRating = 97.0,
            runTimeTicks = TicksConverter.msToTicks(122L * 60_000L),
            isHd = true,
            hasSubtitles = true,
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L57^w_0L0g~B00Ip0#%200?G-oM{")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(played = false, isFavorite = false),
            mediaStreams = movieStreams(1920, 1080, "h264", "SDR", "dts", 6, "DTS-HD MA 5.1", listOf("fr"), listOf("en", "fr"))
        ),
        BaseItemDto(
            id = "mov-chihiro",
            name = "Le Voyage de Chihiro",
            sortName = "Voyage de Chihiro",
            type = "Movie",
            mediaType = "Video",
            overview = "Chihiro, dix ans, a tout d'une petite fille capricieuse. Sur la route de leur nouvelle maison, ses parents découvrent un tunnel mystérieux ouvrant sur un monde peuplé d'esprits.",
            genres = listOf("Animation", "Fantastique", "Aventure"),
            productionYear = 2001,
            dateCreated = "2026-11-30T19:00:00Z",
            officialRating = "Tout public",
            communityRating = 8.6,
            criticRating = 96.0,
            runTimeTicks = TicksConverter.msToTicks(125L * 60_000L),
            isHd = true,
            hasSubtitles = true,
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L45z7V~W00M{00%M00of00of%MRj")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(played = true, isFavorite = true),
            mediaStreams = movieStreams(1920, 1080, "hevc", "SDR", "flac", 6, "FLAC 5.1", listOf("ja", "fr"), listOf("fr", "en"))
        ),
        BaseItemDto(
            id = "mov-haine",
            name = "La Haine",
            sortName = "Haine",
            type = "Movie",
            mediaType = "Video",
            overview = "Vinz, Saïd et Hubert errent dans une cité de banlieue parisienne au lendemain d'une nuit d'émeutes. Vingt-quatre heures en noir et blanc d'une tension implacable.",
            genres = listOf("Drame", "Policier"),
            productionYear = 1995,
            dateCreated = "2026-10-14T21:00:00Z",
            officialRating = "12+",
            communityRating = 8.2,
            criticRating = 100.0,
            runTimeTicks = TicksConverter.msToTicks(98L * 60_000L),
            isHd = true,
            hasSubtitles = true,
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L242%30000~q00%M00Rj00RjM{of")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(played = false, isFavorite = false),
            mediaStreams = movieStreams(3840, 2160, "hevc", "HDR10", "dts", 6, "DTS-HD MA 5.1", listOf("fr"), listOf("en", "fr"))
        ),
        BaseItemDto(
            id = "mov-akira",
            name = "Akira",
            sortName = "Akira",
            type = "Movie",
            mediaType = "Video",
            overview = "Neo-Tokyo, 2019. Tetsuo, jeune motard d'une bande menée par Kaneda, développe d'immenses pouvoirs psychiques après un accident avec un enfant issu d'expériences secrètes.",
            genres = listOf("Animation", "Science-Fiction", "Action"),
            productionYear = 1988,
            dateCreated = "2026-09-18T14:00:00Z",
            officialRating = "16+",
            communityRating = 8.0,
            criticRating = 91.0,
            runTimeTicks = TicksConverter.msToTicks(124L * 60_000L),
            isHd = true,
            hasSubtitles = true,
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L65z9^0f00-V00NH00IV00%2^*Rj")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(played = false, isFavorite = true),
            mediaStreams = movieStreams(3840, 2160, "hevc", "HDR10", "truehd", 6, "Dolby TrueHD 5.1", listOf("ja", "fr"), listOf("fr", "en"))
        ),
        BaseItemDto(
            id = "mov-runlola",
            name = "Cours, Lola, cours",
            sortName = "Cours Lola cours",
            type = "Movie",
            mediaType = "Video",
            overview = "Lola a exactement vingt minutes pour réunir 100 000 marks et sauver son compagnon Manni. Trois boucles temporelles électriques dans les rues de Berlin.",
            genres = listOf("Thriller", "Action"),
            productionYear = 1998,
            dateCreated = "2026-12-01T16:00:00Z",
            officialRating = "12+",
            communityRating = 7.7,
            criticRating = 93.0,
            runTimeTicks = TicksConverter.msToTicks(81L * 60_000L),
            isHd = true,
            hasSubtitles = true,
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L57w^J0L0g~B00Ip00%200?G-oM{")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(played = false),
            mediaStreams = movieStreams(3840, 2160, "av1", "HDR10", "eac3", 6, "DD+ 5.1", listOf("de", "fr"), listOf("fr", "en"))
        ),
        BaseItemDto(
            id = "mov-arrival",
            name = "Premier Contact",
            sortName = "Premier Contact",
            type = "Movie",
            mediaType = "Video",
            overview = "Lorsque de mystérieux vaisseaux venus du fond de l'espace surgissent partout sur Terre, une linguiste est recrutée par l'armée pour décrypter leur langage avant qu'une guerre mondiale n'éclate.",
            genres = listOf("Science-Fiction", "Drame"),
            productionYear = 2016,
            dateCreated = "2026-12-22T09:00:00Z",
            officialRating = "Tout public",
            communityRating = 7.9,
            criticRating = 94.0,
            runTimeTicks = TicksConverter.msToTicks(116L * 60_000L),
            isHd = true,
            hasSubtitles = true,
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L354_20000~q00%M00Rj00RjM{of")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(played = true),
            mediaStreams = movieStreams(3840, 2160, "hevc", "HDR10", "dts", 8, "DTS-HD MA 7.1", listOf("en", "fr"), listOf("fr", "en")),
            people = listOf(BaseItemPerson("p-villeneuve", "Denis Villeneuve", "Réalisateur", "Director"))
        )
    )

    private val baseSeries: List<BaseItemDto> = listOf(
        BaseItemDto(
            id = "ser-severance",
            name = "Severance",
            sortName = "Severance",
            type = "Series",
            overview = "Mark dirige une équipe chez Lumon Industries dont les employés ont subi une intervention chirurgicale dissociant totalement leurs souvenirs professionnels et personnels.",
            genres = listOf("Science-Fiction", "Thriller", "Drame"),
            productionYear = 2022,
            dateCreated = "2026-12-27T18:00:00Z",
            officialRating = "16+",
            communityRating = 8.7,
            criticRating = 97.0,
            runTimeTicks = TicksConverter.msToTicks(52L * 60_000L),
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L35N9T0000~q00%M00Rj00RjM{of")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(unplayedItemCount = 4, isFavorite = true),
            mediaStreams = movieStreams(3840, 2160, "hevc", "DOVI", "eac3", 6, "DD+ Atmos 5.1", listOf("en", "fr"), listOf("fr", "en"))
        ),
        BaseItemDto(
            id = "ser-andor",
            name = "Andor",
            sortName = "Andor",
            type = "Series",
            overview = "Cinq ans avant Rogue One, Cassian Andor entame le parcours qui fera de lui un héros de la Rébellion face à l'emprise croissante de l'Empire galactique.",
            genres = listOf("Science-Fiction", "Action", "Thriller"),
            productionYear = 2022,
            dateCreated = "2026-12-19T14:00:00Z",
            officialRating = "12+",
            communityRating = 8.5,
            criticRating = 96.0,
            runTimeTicks = TicksConverter.msToTicks(48L * 60_000L),
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L4687V0e00~B00R*00-:00xuxuRP")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(unplayedItemCount = 6),
            mediaStreams = movieStreams(3840, 2160, "hevc", "DOVI", "eac3", 6, "DD+ Atmos 5.1", listOf("en", "fr"), listOf("fr", "en"))
        ),
        BaseItemDto(
            id = "ser-bureau",
            name = "Le Bureau des Légendes",
            sortName = "Bureau des Legendes",
            type = "Series",
            overview = "Au sein de la DGSE, un département appelé le Bureau des légendes pilote à distance les agents les plus importants des services de renseignements français.",
            genres = listOf("Thriller", "Drame", "Espionnage"),
            productionYear = 2015,
            dateCreated = "2026-11-10T10:00:00Z",
            officialRating = "12+",
            communityRating = 8.7,
            criticRating = 98.0,
            runTimeTicks = TicksConverter.msToTicks(54L * 60_000L),
            imageBlurHashes = mapOf("Backdrop" to mapOf("b1" to "L242%30000~q00%M00Rj00RjM{of")),
            backdropImageTags = listOf("b1"),
            userData = UserItemDataDto(unplayedItemCount = 10, isFavorite = true),
            mediaStreams = movieStreams(1920, 1080, "h264", "SDR", "eac3", 6, "DD+ 5.1", listOf("fr"), listOf("fr", "en"))
        )
    )

    private val demoEpisodes: List<BaseItemDto> = listOf(
        BaseItemDto(
            id = "ep-sev-s01e01",
            name = "Bonnes nouvelles de l'enfer",
            type = "Episode",
            mediaType = "Video",
            seriesId = "ser-severance",
            seriesName = "Severance",
            seasonId = "sea-sev-1",
            seasonName = "Saison 1",
            parentIndexNumber = 1,
            indexNumber = 1,
            overview = "Mark est promu à la tête d'une équipe de quatre personnes dont le travail reste un mystère absolu.",
            runTimeTicks = TicksConverter.msToTicks(57L * 60_000L),
            userData = UserItemDataDto(played = true)
        ),
        BaseItemDto(
            id = "ep-sev-s01e02",
            name = "Demi-boucle",
            type = "Episode",
            mediaType = "Video",
            seriesId = "ser-severance",
            seriesName = "Severance",
            seasonId = "sea-sev-1",
            seasonName = "Saison 1",
            parentIndexNumber = 1,
            indexNumber = 2,
            overview = "L'équipe forme la nouvelle recrue Helly au raffinement des macrodonnées tandis que Mark prend un jour de congé.",
            runTimeTicks = TicksConverter.msToTicks(55L * 60_000L),
            userData = UserItemDataDto(playbackPositionTicks = TicksConverter.msToTicks(19L * 60_000L))
        ),
        BaseItemDto(
            id = "ep-sev-s01e03",
            name = "À perpétuité",
            type = "Episode",
            mediaType = "Video",
            seriesId = "ser-severance",
            seriesName = "Severance",
            seasonId = "sea-sev-1",
            seasonName = "Saison 1",
            parentIndexNumber = 1,
            indexNumber = 3,
            overview = "Mark emmène son équipe visiter l'aile de la Perpétuité pour inspirer la loyauté envers Lumon.",
            runTimeTicks = TicksConverter.msToTicks(56L * 60_000L),
            userData = UserItemDataDto(played = false)
        ),
        BaseItemDto(
            id = "ep-and-s01e06",
            name = "L'Œil",
            type = "Episode",
            mediaType = "Video",
            seriesId = "ser-andor",
            seriesName = "Andor",
            seasonId = "sea-and-1",
            seasonName = "Saison 1",
            parentIndexNumber = 1,
            indexNumber = 6,
            overview = "À la faveur d'un phénomène céleste spectaculaire, l'équipe d'Aldhani lance son opération audacieuse.",
            runTimeTicks = TicksConverter.msToTicks(54L * 60_000L),
            userData = UserItemDataDto(played = false)
        )
    )

    private val demoAlbums: List<BaseItemDto> = listOf(
        BaseItemDto(
            id = "alb-ram",
            name = "Random Access Memories",
            sortName = "Random Access Memories",
            type = "MusicAlbum",
            albumArtist = "Daft Punk",
            artists = listOf("Daft Punk"),
            genres = listOf("Électronique", "Disco", "Funk"),
            productionYear = 2013,
            dateCreated = "2026-12-10T10:00:00Z",
            communityRating = 9.0,
            childCount = 3,
            overview = "Quatrième album studio du duo français, enregistré sur bande analogique entre Paris et Los Angeles.",
            imageBlurHashes = mapOf("Primary" to mapOf("p1" to "L45N9T0f00-V00NH~BIV00%2^*Rj")),
            userData = UserItemDataDto(isFavorite = true, playCount = 42)
        ),
        BaseItemDto(
            id = "alb-miles",
            name = "Kind of Blue",
            sortName = "Kind of Blue",
            type = "MusicAlbum",
            albumArtist = "Miles Davis",
            artists = listOf("Miles Davis"),
            genres = listOf("Jazz"),
            productionYear = 1959,
            dateCreated = "2026-11-25T10:00:00Z",
            communityRating = 9.4,
            childCount = 2,
            overview = "Chef-d'œuvre du jazz modal enregistré aux studios Columbia 30th Street à New York.",
            imageBlurHashes = mapOf("Primary" to mapOf("p1" to "L242%30000~q00%M00Rj00RjM{of")),
            userData = UserItemDataDto(isFavorite = true, playCount = 28)
        ),
        BaseItemDto(
            id = "alb-moon",
            name = "Moon Safari",
            sortName = "Moon Safari",
            type = "MusicAlbum",
            albumArtist = "AIR",
            artists = listOf("AIR"),
            genres = listOf("Électronique", "Downtempo"),
            productionYear = 1998,
            dateCreated = "2026-12-04T10:00:00Z",
            communityRating = 8.8,
            childCount = 2,
            overview = "Premier album culte du duo versaillais Nicolas Godin et Jean-Benoît Dunckel.",
            userData = UserItemDataDto(playCount = 19)
        )
    )

    private val demoTracks: List<BaseItemDto> = listOf(
        BaseItemDto(
            id = "trk-1", name = "Give Life Back to Music", type = "Audio", mediaType = "Audio",
            albumId = "alb-ram", album = "Random Access Memories", albumArtist = "Daft Punk",
            artists = listOf("Daft Punk"), indexNumber = 1, parentIndexNumber = 1,
            runTimeTicks = TicksConverter.msToTicks(274_000L)
        ),
        BaseItemDto(
            id = "trk-2", name = "Giorgio by Moroder", type = "Audio", mediaType = "Audio",
            albumId = "alb-ram", album = "Random Access Memories", albumArtist = "Daft Punk",
            artists = listOf("Daft Punk"), indexNumber = 2, parentIndexNumber = 1,
            runTimeTicks = TicksConverter.msToTicks(544_000L)
        ),
        BaseItemDto(
            id = "trk-3", name = "Instant Crush", type = "Audio", mediaType = "Audio",
            albumId = "alb-ram", album = "Random Access Memories", albumArtist = "Daft Punk",
            artists = listOf("Daft Punk", "Julian Casablancas"), indexNumber = 3, parentIndexNumber = 1,
            runTimeTicks = TicksConverter.msToTicks(337_000L)
        ),
        BaseItemDto(
            id = "trk-4", name = "So What", type = "Audio", mediaType = "Audio",
            albumId = "alb-miles", album = "Kind of Blue", albumArtist = "Miles Davis",
            artists = listOf("Miles Davis"), indexNumber = 1, parentIndexNumber = 1,
            runTimeTicks = TicksConverter.msToTicks(562_000L)
        ),
        BaseItemDto(
            id = "trk-5", name = "Blue in Green", type = "Audio", mediaType = "Audio",
            albumId = "alb-miles", album = "Kind of Blue", albumArtist = "Miles Davis",
            artists = listOf("Miles Davis"), indexNumber = 2, parentIndexNumber = 1,
            runTimeTicks = TicksConverter.msToTicks(327_000L)
        ),
        BaseItemDto(
            id = "trk-6", name = "La Femme d'Argent", type = "Audio", mediaType = "Audio",
            albumId = "alb-moon", album = "Moon Safari", albumArtist = "AIR",
            artists = listOf("AIR"), indexNumber = 1, parentIndexNumber = 1,
            runTimeTicks = TicksConverter.msToTicks(430_000L)
        ),
        BaseItemDto(
            id = "trk-7", name = "Sexy Boy", type = "Audio", mediaType = "Audio",
            albumId = "alb-moon", album = "Moon Safari", albumArtist = "AIR",
            artists = listOf("AIR"), indexNumber = 2, parentIndexNumber = 1,
            runTimeTicks = TicksConverter.msToTicks(298_000L)
        )
    )

    private val demoPhotos: List<BaseItemDto> = listOf(
        BaseItemDto(
            id = "pho-1", name = "Aube sur le Mont-Blanc", type = "Photo", mediaType = "Photo",
            productionYear = 2026, premiereDate = "2026-08-14T06:42:00Z", width = 6000, height = 4000,
            cameraMake = "FUJIFILM", cameraModel = "X-T5", aperture = 5.6, isoSpeedRating = 160,
            overview = "Chamonix — Crête des Cosmiques à l'heure bleue.",
            imageBlurHashes = mapOf("Primary" to mapOf("p1" to "L45z7V~W00M{00%M00of00of%MRj"))
        ),
        BaseItemDto(
            id = "pho-2", name = "Pluie nocturne à Shinjuku", type = "Photo", mediaType = "Photo",
            productionYear = 2026, premiereDate = "2026-04-03T22:18:00Z", width = 5472, height = 3648,
            cameraMake = "LEICA", cameraModel = "Q3", aperture = 1.7, isoSpeedRating = 1600,
            overview = "Reflets sur l'asphalte d'Omoide Yokocho.",
            imageBlurHashes = mapOf("Primary" to mapOf("p1" to "L65z9^0f00-V00NH00IV00%2^*Rj"))
        ),
        BaseItemDto(
            id = "pho-3", name = "Falaises d'Étretat · Marée basse", type = "Photo", mediaType = "Photo",
            productionYear = 2025, premiereDate = "2025-10-19T17:50:00Z", width = 6240, height = 4160,
            cameraMake = "SONY", cameraModel = "A7C II", aperture = 8.0, isoSpeedRating = 100,
            overview = "Lumière rasante de fin d'automne sur la côte d'Albâtre.",
            imageBlurHashes = mapOf("Primary" to mapOf("p1" to "L88o:i0e0M~B00R*9Z-:00xuxuRP"))
        ),
        BaseItemDto(
            id = "pho-4", name = "Vieux-Port · Brume matinale", type = "Photo", mediaType = "Photo",
            productionYear = 2025, premiereDate = "2025-06-08T07:05:00Z", width = 6000, height = 4000,
            cameraMake = "FUJIFILM", cameraModel = "X100VI", aperture = 4.0, isoSpeedRating = 200,
            overview = "Marseille — Embarcadère du Frioul.",
            imageBlurHashes = mapOf("Primary" to mapOf("p1" to "L57^w_0L0g~B00Ip0#%200?G-oM{"))
        )
    )

    private val demoBooks: List<BaseItemDto> = listOf(
        BaseItemDto(
            id = "bk-incal", name = "L'Incal — Édition Intégrale", sortName = "Incal",
            type = "Book", container = "cbz", productionYear = 1981,
            artists = listOf("Mœbius", "Alejandro Jodorowsky"), genres = listOf("Bande Dessinée", "Science-Fiction"),
            overview = "John Difool, détective privé de classe R, hérite malgré lui de l'Incal Lumière dans les bas-fonds d'une cité-puits vertigineuse.",
            communityRating = 9.1, userData = UserItemDataDto(isFavorite = true)
        ),
        BaseItemDto(
            id = "bk-blacksad", name = "Blacksad · Quelque part entre les ombres", sortName = "Blacksad",
            type = "Book", container = "pdf", productionYear = 2000,
            artists = listOf("Juan Díaz Canales", "Juanjo Guarnido"), genres = listOf("Bande Dessinée", "Polar"),
            overview = "Dans une Amérique des années 50 peuplée d'animaux anthropomorphes, le détective John Blacksad enquête sur le meurtre d'une ancienne actrice.",
            communityRating = 8.9
        ),
        BaseItemDto(
            id = "bk-dune", name = "Dune — Tome 1", sortName = "Dune",
            type = "Book", container = "epub", productionYear = 1965,
            artists = listOf("Frank Herbert"), genres = listOf("Roman", "Science-Fiction"),
            overview = "Sur la planète désertique Arrakis, unique source de l'Épice gériatrique, la maison Atréides affronte le piège impérial.",
            communityRating = 9.3
        )
    )

    private fun withUserOverrides(item: BaseItemDto): BaseItemDto {
        val played = playedOverrides[item.id] ?: item.userData?.played ?: false
        val fav = favoriteOverrides[item.id] ?: item.userData?.isFavorite ?: false
        return item.copy(
            userData = (item.userData ?: UserItemDataDto()).copy(played = played, isFavorite = fav)
        )
    }

    fun setPlayed(id: String, played: Boolean) { playedOverrides[id] = played }
    fun setFavorite(id: String, fav: Boolean) { favoriteOverrides[id] = fav }

    fun homeFeed(): HomeFeedData {
        val movies = baseMovies.map(::withUserOverrides)
        val series = baseSeries.map(::withUserOverrides)
        val albums = demoAlbums.map(::withUserOverrides)
        val episodes = demoEpisodes.map(::withUserOverrides)
        return HomeFeedData(
            libraries = libraries,
            heroItems = listOf(movies[0], movies[1], series[0], movies[4]),
            resumeItems = listOf(movies[0], episodes[1]),
            nextUpItems = listOf(episodes[1], episodes[3]),
            latestByLibrary = listOf(
                LibraryShelf(libraries[0], movies),
                LibraryShelf(libraries[1], series),
                LibraryShelf(libraries[2], albums),
                LibraryShelf(libraries[3], demoPhotos),
                LibraryShelf(libraries[4], demoBooks)
            )
        )
    }

    fun filtersFor(libraryId: String?): Filters2Response {
        val pool = itemsForLibraryId(libraryId)
        return Filters2Response(
            genres = pool.flatMap { it.genres }.distinct().sorted(),
            years = pool.mapNotNull { it.productionYear }.distinct().sortedDescending(),
            officialRatings = pool.mapNotNull { it.officialRating }.distinct().sorted()
        )
    }

    fun queryLibrary(
        libraryId: String?,
        collectionType: String?,
        filterState: LibraryFilterState
    ): LibraryPageResult {
        val pool = itemsForLibraryId(libraryId ?: collectionType).map(::withUserOverrides)
        val filtered = MediaFilterEngine.applyClientRefinement(pool, filterState)
        val sorted = MediaFilterEngine.sortClientItems(filtered, filterState)
        return LibraryPageResult(items = sorted, totalCount = sorted.size, hasMore = false)
    }

    fun detailFor(itemId: String): DetailBundle {
        val all = (baseMovies + baseSeries + demoEpisodes + demoAlbums + demoPhotos + demoBooks).map(::withUserOverrides)
        val item = all.firstOrNull { it.id == itemId } ?: baseMovies.first()
        return when (item.type) {
            "Series" -> {
                val season = BaseItemDto(
                    id = if (item.id == "ser-severance") "sea-sev-1" else "sea-and-1",
                    name = "Saison 1",
                    type = "Season",
                    indexNumber = 1
                )
                val eps = demoEpisodes.filter { it.seriesId == item.id }.map(::withUserOverrides)
                DetailBundle(
                    item = item,
                    seasons = listOf(season),
                    episodesBySeason = mapOf(season.id to eps),
                    similar = baseSeries.filterNot { it.id == item.id }.map(::withUserOverrides)
                )
            }
            "MusicAlbum" -> DetailBundle(
                item = item,
                tracks = demoTracks.filter { it.albumId == item.id },
                similar = demoAlbums.filterNot { it.id == item.id }
            )
            else -> DetailBundle(
                item = item,
                similar = baseMovies.filterNot { it.id == item.id }.take(5).map(::withUserOverrides),
                segments = segmentsFor(item.id)
            )
        }
    }

    fun episodesForSeason(seriesId: String, seasonId: String): List<BaseItemDto> =
        demoEpisodes.filter { it.seriesId == seriesId && (it.seasonId == seasonId || seasonId.isBlank()) }
            .map(::withUserOverrides)

    fun itemsForPerson(personId: String): List<BaseItemDto> =
        (baseMovies + baseSeries).filter { item -> item.people.any { it.id == personId } }
            .map(::withUserOverrides)

    fun search(query: String): Map<String, List<BaseItemDto>> {
        val q = query.trim().lowercase()
        val matched = (baseMovies + baseSeries + demoAlbums + demoTracks + demoPhotos + demoBooks)
            .map(::withUserOverrides)
            .filter {
                it.name.lowercase().contains(q) ||
                    it.overview.orEmpty().lowercase().contains(q) ||
                    it.genres.any { g -> g.lowercase().contains(q) } ||
                    it.artists.any { a -> a.lowercase().contains(q) }
            }
        return matched.groupBy {
            when (it.type) {
                "Movie" -> "Films"
                "Series", "Episode" -> "Séries"
                "MusicAlbum", "Audio" -> "Musique"
                "Photo" -> "Photos"
                "Book" -> "Livres & BD"
                else -> "Autres"
            }
        }
    }

    fun segmentsFor(itemId: String): List<MediaSegmentDto> = listOf(
        MediaSegmentDto(
            id = "seg-intro-$itemId",
            itemId = itemId,
            type = "Intro",
            startTicks = TicksConverter.msToTicks(15_000L),
            endTicks = TicksConverter.msToTicks(90_000L)
        ),
        MediaSegmentDto(
            id = "seg-outro-$itemId",
            itemId = itemId,
            type = "Outro",
            startTicks = TicksConverter.msToTicks(3_200_000L),
            endTicks = TicksConverter.msToTicks(3_360_000L)
        )
    )

    fun allTracks(): List<BaseItemDto> = demoTracks

    fun lyricsFor(itemId: String): LyricDto = LyricDto(
        lyrics = listOf(
            LyricLineDto("When I was fifteen, sixteen, when I really started to play guitar", TicksConverter.msToTicks(5_000)),
            LyricLineDto("I definitely wanted to become a musician", TicksConverter.msToTicks(12_000)),
            LyricLineDto("It was almost impossible because the dream was so big", TicksConverter.msToTicks(20_000)),
            LyricLineDto("Once you free your mind about a concept of harmony and of music being correct", TicksConverter.msToTicks(30_000)),
            LyricLineDto("You can do whatever you want", TicksConverter.msToTicks(40_000)),
            LyricLineDto("My name is Giovanni Giorgio, but everybody calls me Giorgio", TicksConverter.msToTicks(48_000))
        )
    )

    fun resolveDemoPlayback(item: BaseItemDto): ResolvedPlayback = ResolvedPlayback(
        streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
        playMethod = PlayMethod.DIRECT_PLAY,
        mediaSourceId = "demo-ms-${item.id}",
        playSessionId = "demo-session",
        startPositionMs = TicksConverter.ticksToMs(item.userData?.playbackPositionTicks),
        isHls = false,
        audioTracks = item.audioStreams,
        subtitleTracks = item.subtitleStreams,
        externalSubtitles = emptyList(),
        selectedAudioIndex = item.audioStreams.firstOrNull()?.index,
        selectedSubtitleIndex = item.subtitleStreams.firstOrNull()?.index,
        container = "mp4",
        bitrate = 24_500_000
    )

    fun liveTvGuide(): LiveTvGuideData {
        val now = Instant.now().truncatedTo(ChronoUnit.MINUTES)
        val startBase = now.minus(25, ChronoUnit.MINUTES)
        val channels = listOf(
            BaseItemDto(id = "ch-arte", name = "ARTE HD", channelNumber = "7", type = "TvChannel"),
            BaseItemDto(id = "ch-f2", name = "France 2 UHD", channelNumber = "2", type = "TvChannel"),
            BaseItemDto(id = "ch-f5", name = "France 5", channelNumber = "5", type = "TvChannel"),
            BaseItemDto(id = "ch-mezz", name = "Mezzo Live", channelNumber = "260", type = "TvChannel")
        )
        fun prog(chId: String, suffix: String, title: String, offsetMin: Long, durMin: Long, desc: String): BaseItemDto =
            BaseItemDto(
                id = "$chId-$suffix",
                channelId = chId,
                name = title,
                type = "Program",
                overview = desc,
                startDate = startBase.plus(offsetMin, ChronoUnit.MINUTES).toString(),
                endDate = startBase.plus(offsetMin + durMin, ChronoUnit.MINUTES).toString()
            )
        val programs = mapOf(
            "ch-arte" to listOf(
                prog("ch-arte", "1", "Le Dessous des Cartes", 0, 45, "Décryptage géopolitique hebdomadaire."),
                prog("ch-arte", "2", "Cinema : Paris, Texas (VOST)", 45, 145, "Palme d'Or de Wim Wenders, copie restaurée 4K."),
                prog("ch-arte", "3", "Tracks — Architecture sonore", 190, 50, "Voyage dans les studios analogiques européens.")
            ),
            "ch-f2" to listOf(
                prog("ch-f2", "1", "Journal 20h00", 0, 40, "L'édition nationale en direct."),
                prog("ch-f2", "2", "Envoyé Spécial", 40, 110, "Grands reportages et enquêtes de terrain."),
                prog("ch-f2", "3", "Complément d'Enquête", 150, 75, "Magazine d'investigation.")
            ),
            "ch-f5" to listOf(
                prog("ch-f5", "1", "C dans l'air", 0, 65, "Débat d'actualité en direct."),
                prog("ch-f5", "2", "La Grande Librairie", 65, 95, "Rencontres littéraires et essais de la semaine.")
            ),
            "ch-mezz" to listOf(
                prog("ch-mezz", "1", "Orchestre Philharmonique de Berlin", 0, 95, "Mahler : Symphonie n°5 en ut dièse mineur."),
                prog("ch-mezz", "2", "Jazz à Vienne — Archive 4K", 95, 85, "Concert intégral au Théâtre Antique.")
            )
        )
        val hydratedChannels = channels.map { ch ->
            val current = programs[ch.id]?.firstOrNull()
            ch.copy(
                currentProgram = current?.let {
                    LiveTvProgramSummary(it.id, it.name, it.overview, it.startDate, it.endDate, ch.id)
                }
            )
        }
        return LiveTvGuideData(channels = hydratedChannels, programsByChannel = programs, recordings = emptyList())
    }

    private fun itemsForLibraryId(idOrType: String?): List<BaseItemDto> = when (idOrType?.lowercase()) {
        "lib-movies", "movies" -> baseMovies
        "lib-series", "tvshows" -> baseSeries
        "lib-music", "music" -> demoAlbums
        "lib-photos", "photos", "homevideos" -> demoPhotos
        "lib-books", "books" -> demoBooks
        else -> baseMovies + baseSeries
    }
}
