package com.kino.tv.feature.detail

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
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.kino.tv.core.data.DetailBundle
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.designsystem.components.KinoAmbientBackdrop
import com.kino.tv.core.designsystem.components.KinoCircleIconButton
import com.kino.tv.core.designsystem.components.KinoFilterChip
import com.kino.tv.core.designsystem.components.KinoPillButton
import com.kino.tv.core.designsystem.components.KinoPosterCard
import com.kino.tv.core.designsystem.components.KinoSquareCard
import com.kino.tv.core.designsystem.components.KinoTvSurface
import com.kino.tv.core.designsystem.components.KinoWideCard
import com.kino.tv.core.designsystem.components.TechBadgeRow
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.MediaFilterEngine
import com.kino.tv.core.domain.TicksConverter
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.core.network.model.BaseItemPerson
import kotlinx.coroutines.launch

/**
 * Unified editorial Detail screen adapting natively to Movies, Series (Seasons + Episodes),
 * Music Albums (Tracklist + Instant Mix), Photos, and Books/Comics.
 */
@Composable
fun DetailScreen(
    session: KinoSession,
    repository: MediaRepository,
    itemId: String,
    onOpenItem: (BaseItemDto) -> Unit,
    onPlayVideo: (item: BaseItemDto, audioIndex: Int?, subtitleIndex: Int?) -> Unit,
    onPlayMusicQueue: (tracks: List<BaseItemDto>, startIndex: Int) -> Unit,
    onOpenPhoto: (BaseItemDto) -> Unit,
    onOpenBook: (BaseItemDto) -> Unit
) {
    val scope = rememberCoroutineScope()
    var bundle by remember(itemId) { mutableStateOf<DetailBundle?>(null) }
    var isLoading by remember(itemId) { mutableStateOf(true) }
    var selectedSeasonId by remember(itemId) { mutableStateOf<String?>(null) }
    var episodesBySeason by remember(itemId) { mutableStateOf<Map<String, List<BaseItemDto>>>(emptyMap()) }

    var selectedAudioIndex by remember(itemId) { mutableStateOf<Int?>(null) }
    var selectedSubtitleIndex by remember(itemId) { mutableStateOf<Int?>(null) }
    var isPlayed by remember(itemId) { mutableStateOf(false) }
    var isFavorite by remember(itemId) { mutableStateOf(false) }

    var selectedPerson by remember(itemId) { mutableStateOf<BaseItemPerson?>(null) }
    var personFilmography by remember(itemId) { mutableStateOf<List<BaseItemDto>>(emptyList()) }

    LaunchedEffect(itemId) {
        isLoading = true
        runCatching { repository.loadItemDetail(session, itemId) }
            .onSuccess { loaded ->
                bundle = loaded
                episodesBySeason = loaded.episodesBySeason
                selectedSeasonId = loaded.seasons.firstOrNull()?.id
                isPlayed = loaded.item.userData?.played ?: false
                isFavorite = loaded.item.userData?.isFavorite ?: false
                selectedAudioIndex = loaded.item.audioStreams.firstOrNull { it.isDefault }?.index
                    ?: loaded.item.audioStreams.firstOrNull()?.index
                selectedSubtitleIndex = loaded.item.subtitleStreams.firstOrNull { it.isDefault }?.index
            }
        isLoading = false
    }

    if (isLoading && bundle == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)
        ) {
            Text(text = "Chargement de la fiche...", style = KinoTheme.typography.metaLine)
        }
        return
    }

    val loaded = bundle ?: return
    val item = loaded.item
    val backdropUrl = remember(item.id) { repository.resolveImageUrl(session, item, "Backdrop", 960) }
    val logoUrl = remember(item.id) { repository.resolveImageUrl(session, item, "Logo", 540) }
    val techBadges = remember(item.id) { MediaFilterEngine.extractTechSpecs(item) }

    Box(modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)) {
        KinoAmbientBackdrop(
            imageUrl = backdropUrl,
            blurHash = item.backdropBlurHash ?: item.primaryBlurHash,
            modifier = Modifier.fillMaxWidth().height(440.dp).align(Alignment.TopCenter)
        )

        LazyColumn(
            contentPadding = PaddingValues(bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
            modifier = Modifier.fillMaxSize()
        ) {
                // Hero Metadata + Actions Block
                item(key = "detail_hero") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = KinoMetrics.HorizontalMargin,
                                end = KinoMetrics.HorizontalMargin,
                                top = 46.dp
                            )
                    ) {
                        if (!item.taglines.firstOrNull().isNullOrBlank()) {
                            Text(
                                text = item.taglines.first().uppercase(),
                                style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass)
                            )
                            Spacer(Modifier.height(6.dp))
                        }

                        if (logoUrl.isNotBlank()) {
                            AsyncImage(
                                model = logoUrl,
                                contentDescription = item.name,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.CenterStart,
                                modifier = Modifier.height(78.dp).width(420.dp)
                            )
                        } else {
                            Text(
                                text = item.name,
                                style = KinoTheme.typography.displayHero,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(640.dp)
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        val metaLine = buildList {
                            item.albumArtist?.takeIf { it.isNotBlank() }?.let { add(it) }
                            item.productionYear?.let { add(it.toString()) }
                            TicksConverter.formatDuration(item.runTimeTicks).takeIf { it.isNotBlank() }?.let { add(it) }
                            item.officialRating?.takeIf { it.isNotBlank() }?.let { add(it) }
                            item.communityRating?.let { add("★ ${"%.1f".format(it)}") }
                            item.criticRating?.let { add("${it.toInt()}% Critique") }
                            if (item.genres.isNotEmpty()) add(item.genres.take(3).joinToString(" · "))
                        }.joinToString("   ·   ")

                        if (metaLine.isNotBlank()) {
                            Text(text = metaLine, style = KinoTheme.typography.metaLine)
                            Spacer(Modifier.height(10.dp))
                        }

                        if (techBadges.isNotEmpty()) {
                            TechBadgeRow(badges = techBadges)
                            Spacer(Modifier.height(14.dp))
                        }

                        if (!item.overview.isNullOrBlank()) {
                            Text(
                                text = item.overview,
                                style = KinoTheme.typography.bodyOverview,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(620.dp)
                            )
                            Spacer(Modifier.height(20.dp))
                        }

                        // Primary CTA Row tailored by media type
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (item.type) {
                                "MusicAlbum" -> {
                                    KinoPillButton(
                                        label = "Écouter l'album",
                                        icon = Icons.Rounded.PlayArrow,
                                        emphasized = true,
                                        onClick = {
                                            if (loaded.tracks.isNotEmpty()) onPlayMusicQueue(loaded.tracks, 0)
                                        }
                                    )
                                    KinoPillButton(
                                        label = "Mix instantané",
                                        icon = Icons.Rounded.Shuffle,
                                        onClick = {
                                            scope.launch {
                                                val mix = runCatching { repository.getInstantMix(session, item.id) }
                                                    .getOrDefault(loaded.tracks)
                                                if (mix.isNotEmpty()) onPlayMusicQueue(mix, 0)
                                            }
                                        }
                                    )
                                }
                                "Photo" -> {
                                    KinoPillButton(
                                        label = "Afficher en plein écran",
                                        icon = Icons.Rounded.Photo,
                                        emphasized = true,
                                        onClick = { onOpenPhoto(item) }
                                    )
                                }
                                "Book" -> {
                                    KinoPillButton(
                                        label = "Ouvrir le lecteur",
                                        icon = Icons.Rounded.AutoStories,
                                        emphasized = true,
                                        onClick = { onOpenBook(item) }
                                    )
                                }
                                "Series" -> {
                                    val firstEpisode = selectedSeasonId?.let { episodesBySeason[it]?.firstOrNull() }
                                    KinoPillButton(
                                        label = if (firstEpisode != null) "Lire S01 · E01" else "Lecture",
                                        icon = Icons.Rounded.PlayArrow,
                                        emphasized = true,
                                        onClick = {
                                            firstEpisode?.let { onPlayVideo(it, null, null) }
                                        }
                                    )
                                }
                                else -> {
                                    val remaining = TicksConverter.formatRemaining(
                                        item.runTimeTicks,
                                        item.userData?.playbackPositionTicks
                                    )
                                    KinoPillButton(
                                        label = if (item.playedFraction > 0.01f && remaining.isNotBlank()) {
                                            "Reprendre  ·  $remaining"
                                        } else {
                                            "Lecture"
                                        },
                                        icon = Icons.Rounded.PlayArrow,
                                        emphasized = true,
                                        onClick = { onPlayVideo(item, selectedAudioIndex, selectedSubtitleIndex) }
                                    )
                                }
                            }

                            KinoCircleIconButton(
                                icon = Icons.Rounded.Check,
                                contentDescription = if (isPlayed) "Marquer non vu" else "Marquer vu",
                                active = isPlayed,
                                onClick = {
                                    scope.launch {
                                        runCatching { repository.togglePlayed(session, item) }
                                            .onSuccess { isPlayed = it }
                                    }
                                }
                            )
                            KinoCircleIconButton(
                                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favori",
                                active = isFavorite,
                                onClick = {
                                    scope.launch {
                                        runCatching { repository.toggleFavorite(session, item) }
                                            .onSuccess { isFavorite = it }
                                    }
                                }
                            )
                        }

                        // Inline Audio & Subtitle pre-selectors (no popup menu!)
                        if (item.audioStreams.size > 1 || item.subtitleStreams.isNotEmpty()) {
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (item.audioStreams.isNotEmpty()) {
                                    val currentAudio = item.audioStreams.firstOrNull { it.index == selectedAudioIndex }
                                        ?: item.audioStreams.first()
                                    KinoFilterChip(
                                        label = "Audio : ${currentAudio.displayTitle ?: currentAudio.language?.uppercase() ?: "Piste"}",
                                        selected = false,
                                        leadingIcon = Icons.Rounded.GraphicEq,
                                        onClick = {
                                            val idx = item.audioStreams.indexOfFirst { it.index == selectedAudioIndex }
                                            selectedAudioIndex = item.audioStreams[(idx + 1) % item.audioStreams.size].index
                                        }
                                    )
                                }
                                if (item.subtitleStreams.isNotEmpty()) {
                                    val currentSub = item.subtitleStreams.firstOrNull { it.index == selectedSubtitleIndex }
                                    KinoFilterChip(
                                        label = "Sous-titres : ${currentSub?.displayTitle ?: currentSub?.language?.uppercase() ?: "Désactivés"}",
                                        selected = currentSub != null,
                                        leadingIcon = Icons.Rounded.Subtitles,
                                        onClick = {
                                            val allOptions: List<Int?> = listOf(null) + item.subtitleStreams.map { it.index }
                                            val idx = allOptions.indexOf(selectedSubtitleIndex)
                                            selectedSubtitleIndex = allOptions[(idx + 1) % allOptions.size]
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Series Seasons & Episodes Section
                if (loaded.seasons.isNotEmpty()) {
                    item(key = "seasons_section") {
                        Column {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(loaded.seasons, key = { it.id }) { season ->
                                    KinoFilterChip(
                                        label = season.name,
                                        selected = selectedSeasonId == season.id,
                                        onClick = {
                                            selectedSeasonId = season.id
                                            if (episodesBySeason[season.id] == null) {
                                                scope.launch {
                                                    val eps = runCatching {
                                                        repository.loadSeasonEpisodes(session, item.id, season.id)
                                                    }.getOrDefault(emptyList())
                                                    episodesBySeason = episodesBySeason + (season.id to eps)
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            val activeEpisodes = selectedSeasonId?.let { episodesBySeason[it] }.orEmpty()
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(activeEpisodes, key = { it.id }) { ep ->
                                    KinoWideCard(
                                        item = ep,
                                        imageUrl = repository.resolveImageUrl(session, ep, "Primary", 640),
                                        onClick = { onPlayVideo(ep, null, null) },
                                        width = 290.dp
                                    )
                                }
                            }
                        }
                    }
                }

                // Music Album Tracklist
                if (loaded.tracks.isNotEmpty()) {
                    item(key = "album_tracks") {
                        Column(
                            modifier = Modifier.padding(horizontal = KinoMetrics.HorizontalMargin),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = "PISTES", style = KinoTheme.typography.eyebrow)
                            Spacer(Modifier.height(6.dp))
                            loaded.tracks.forEachIndexed { idx, track ->
                                TrackListRow(
                                    index = track.indexNumber ?: (idx + 1),
                                    title = track.name,
                                    artist = track.artists.joinToString(", ").ifBlank { item.albumArtist.orEmpty() },
                                    duration = TicksConverter.formatClockMs(TicksConverter.ticksToMs(track.runTimeTicks)),
                                    onClick = { onPlayMusicQueue(loaded.tracks, idx) }
                                )
                            }
                        }
                    }
                }

                // Cast & Crew (clickable to inspect actor's filmography on your Jellyfin!)
                if (item.people.isNotEmpty()) {
                    item(key = "cast_section") {
                        Column {
                            Text(
                                text = "Distribution & Équipe",
                                style = KinoTheme.typography.headlineSection,
                                modifier = Modifier.padding(horizontal = KinoMetrics.HorizontalMargin)
                            )
                            Spacer(Modifier.height(14.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(item.people.take(18), key = { "${it.id}_${it.role}" }) { person ->
                                    PersonPortraitChip(
                                        person = person,
                                        selected = selectedPerson?.id == person.id,
                                        onClick = {
                                            selectedPerson = person
                                            scope.launch {
                                                personFilmography = runCatching {
                                                    repository.loadItemsForPerson(session, person.id)
                                                }.getOrDefault(emptyList())
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline Person Filmography Shelf when a cast member is clicked
                if (selectedPerson != null && personFilmography.isNotEmpty()) {
                    item(key = "person_filmography") {
                        Column {
                            Text(
                                text = "Dans ta médiathèque avec ${selectedPerson!!.name}",
                                style = KinoTheme.typography.headlineSection.copy(color = KinoPalette.Brass),
                                modifier = Modifier.padding(horizontal = KinoMetrics.HorizontalMargin)
                            )
                            Spacer(Modifier.height(12.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(personFilmography, key = { "pf_${it.id}" }) { film ->
                                    KinoPosterCard(
                                        item = film,
                                        imageUrl = repository.resolveImageUrl(session, film, "Primary", 420),
                                        onClick = { onOpenItem(film) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Similar Titles
                if (loaded.similar.isNotEmpty()) {
                    item(key = "similar_section") {
                        Column {
                            Text(
                                text = if (item.type == "MusicAlbum") "Autres albums" else "Titres similaires",
                                style = KinoTheme.typography.headlineSection,
                                modifier = Modifier.padding(horizontal = KinoMetrics.HorizontalMargin)
                            )
                            Spacer(Modifier.height(12.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                items(loaded.similar, key = { "sim_${it.id}" }) { sim ->
                                    if (sim.type == "MusicAlbum") {
                                        KinoSquareCard(
                                            item = sim,
                                            imageUrl = repository.resolveImageUrl(session, sim, "Primary", 420),
                                            onClick = { onOpenItem(sim) }
                                        )
                                    } else {
                                        KinoPosterCard(
                                            item = sim,
                                            imageUrl = repository.resolveImageUrl(session, sim, "Primary", 420),
                                            onClick = { onOpenItem(sim) }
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

@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
private fun TrackListRow(
    index: Int,
    title: String,
    artist: String,
    duration: String,
    onClick: () -> Unit
) {
    KinoTvSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(0.75f),
        shape = RoundedCornerShape(8.dp),
        containerColor = KinoPalette.Surface1.copy(alpha = 0.8f),
        focusedContainerColor = KinoPalette.FocusSurface,
        contentColor = KinoPalette.InkPrimary,
        focusedContentColor = KinoPalette.OnFocusSurface,
        borderColor = Color.Transparent,
        focusedBorderColor = KinoPalette.FocusSurface,
        borderWidth = 0.dp,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.015f
    ) {
        val fg = androidx.tv.material3.LocalContentColor.current
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 13.dp)
        ) {
            Text(
                text = "%02d".format(index),
                style = KinoTheme.typography.techSpec.copy(
                    color = if (fg == KinoPalette.OnFocusSurface) fg else KinoPalette.Brass
                ),
                modifier = Modifier.width(34.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = KinoTheme.typography.titleCard.copy(color = fg),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (artist.isNotBlank()) {
                    Text(
                        text = artist,
                        style = KinoTheme.typography.metaLine.copy(
                            fontSize = 12.sp,
                            color = fg.copy(alpha = 0.72f)
                        ),
                        maxLines = 1
                    )
                }
            }
            Text(
                text = duration,
                style = KinoTheme.typography.techSpec.copy(color = fg.copy(alpha = 0.85f))
            )
        }
    }
}

@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
private fun PersonPortraitChip(
    person: BaseItemPerson,
    selected: Boolean,
    onClick: () -> Unit
) {
    val initials = remember(person.name) {
        person.name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
    }

    KinoTvSurface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        containerColor = if (selected) KinoPalette.BrassWash else KinoPalette.Surface1,
        focusedContainerColor = KinoPalette.FocusSurface,
        contentColor = KinoPalette.InkPrimary,
        focusedContentColor = KinoPalette.OnFocusSurface,
        borderColor = if (selected) KinoPalette.BrassBorder else KinoPalette.Hairline,
        focusedBorderColor = KinoPalette.FocusSurface,
        borderWidth = 1.dp,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.03f
    ) {
        val fg = androidx.tv.material3.LocalContentColor.current
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(fg.copy(alpha = 0.12f))
            ) {
                Text(
                    text = initials.ifBlank { "?" },
                    style = KinoTheme.typography.titleCard.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = if (fg == KinoPalette.OnFocusSurface) fg else KinoPalette.Brass
                    )
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = person.name,
                    style = KinoTheme.typography.titleCard.copy(color = fg),
                    maxLines = 1
                )
                val roleLabel = person.role?.takeIf { it.isNotBlank() } ?: person.type
                if (roleLabel.isNotBlank()) {
                    Text(
                        text = roleLabel,
                        style = KinoTheme.typography.metaLine.copy(
                            fontSize = 12.sp,
                            color = fg.copy(alpha = 0.72f)
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
