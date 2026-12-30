package com.kino.tv.feature.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.kino.tv.core.data.HomeFeedData
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.designsystem.components.KinoAmbientBackdrop
import com.kino.tv.core.designsystem.components.KinoFilterChip
import com.kino.tv.core.designsystem.components.KinoPillButton
import com.kino.tv.core.designsystem.components.KinoPosterCard
import com.kino.tv.core.designsystem.components.KinoSquareCard
import com.kino.tv.core.designsystem.components.KinoWideCard
import com.kino.tv.core.designsystem.components.ProvideCinemaScrollAnchor
import com.kino.tv.core.designsystem.components.TechBadgeRow
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.LibraryFilterState
import com.kino.tv.core.domain.MediaFilterEngine
import com.kino.tv.core.domain.TicksConverter
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import kotlinx.coroutines.delay

/**
 * Kino Home Screen — Living Cinema Stage.
 * Debounces backdrop & ambient wash updates (260ms) so fast D-pad gliding never thrashes GPU/network.
 */
@Composable
fun HomeScreen(
    session: KinoSession,
    repository: MediaRepository,
    feed: HomeFeedData?,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onOpenItem: (BaseItemDto) -> Unit,
    onPlayItem: (BaseItemDto) -> Unit,
    onOpenLibraryWithPreset: (libraryId: String, collectionType: String?, title: String, state: LibraryFilterState) -> Unit
) {
    if (isLoading && feed == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(KinoPalette.Canvas)
        ) {
            Text(text = "Chargement de la salle...", style = KinoTheme.typography.metaLine)
        }
        return
    }

    if (feed == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(KinoPalette.Canvas)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = error ?: "Impossible de charger l'accueil Jellyfin.",
                    style = KinoTheme.typography.bodyOverview
                )
                Spacer(Modifier.height(16.dp))
                KinoPillButton(label = "Réessayer", emphasized = true, onClick = onRetry)
            }
        }
        return
    }

    val initialHero = feed.heroItems.firstOrNull() ?: feed.resumeItems.firstOrNull()
    var pendingStageItem by remember(feed) { mutableStateOf(initialHero) }
    var stageItem by remember(feed) { mutableStateOf(initialHero) }

    // 260ms debounce prevents backdrop/network thrash when holding D-pad Right
    LaunchedEffect(pendingStageItem?.id) {
        if (pendingStageItem != null && pendingStageItem?.id != stageItem?.id) {
            delay(260L)
            stageItem = pendingStageItem
        }
    }

    val backdropUrl = stageItem?.let { repository.resolveImageUrl(session, it, "Backdrop", 1600) }.orEmpty()
    val logoUrl = stageItem?.let { repository.resolveImageUrl(session, it, "Logo", 640) }.orEmpty()

    Box(modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)) {
        // Living Cinema Stage Backdrop
        KinoAmbientBackdrop(
            imageUrl = backdropUrl,
            blurHash = stageItem?.backdropBlurHash ?: stageItem?.primaryBlurHash,
            modifier = Modifier
                .fillMaxWidth()
                .height(430.dp)
                .align(Alignment.TopCenter)
        )

        ProvideCinemaScrollAnchor(anchorFraction = 0.08f) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 52.dp),
                verticalArrangement = Arrangement.spacedBy(KinoMetrics.RowSpacing),
                modifier = Modifier.fillMaxSize()
            ) {
                // Hero Stage Header
                if (stageItem != null) {
                    item(key = "hero_stage") {
                        HeroStageSection(
                            item = stageItem!!,
                            logoUrl = logoUrl,
                            onPlay = { onPlayItem(stageItem!!) },
                            onDetails = { onOpenItem(stageItem!!) }
                        )
                    }
                }

                // 1. Continue Watching (16:9 wide cards)
                if (feed.resumeItems.isNotEmpty()) {
                    item(key = "row_resume") {
                        ShelfHeader(title = "Reprendre la lecture")
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                            horizontalArrangement = Arrangement.spacedBy(KinoMetrics.CardSpacing)
                        ) {
                            items(feed.resumeItems, key = { "res_${it.id}" }) { item ->
                                KinoWideCard(
                                    item = item,
                                    imageUrl = repository.resolveImageUrl(session, item, "Backdrop", 640),
                                    onClick = { onPlayItem(item) },
                                    onFocused = { pendingStageItem = item }
                                )
                            }
                        }
                    }
                }

                // 2. Next Up (TV Episodes)
                if (feed.nextUpItems.isNotEmpty()) {
                    item(key = "row_next_up") {
                        ShelfHeader(title = "À suivre")
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                            horizontalArrangement = Arrangement.spacedBy(KinoMetrics.CardSpacing)
                        ) {
                            items(feed.nextUpItems, key = { "nxt_${it.id}" }) { ep ->
                                KinoWideCard(
                                    item = ep,
                                    imageUrl = repository.resolveImageUrl(session, ep, "Backdrop", 640),
                                    onClick = { onPlayItem(ep) },
                                    onFocused = { pendingStageItem = ep }
                                )
                            }
                        }
                    }
                }

                // 3. Smart 2.0 Quick-Filter Shortcuts (1-click jump into sorted/filtered library)
                val primaryMovieLib = feed.libraries.firstOrNull {
                    it.collectionType.equals("movies", true)
                } ?: feed.libraries.firstOrNull()
                if (primaryMovieLib != null) {
                    item(key = "row_smart_shortcuts") {
                        val presets = remember(primaryMovieLib.collectionType) {
                            MediaFilterEngine.presetsForCollection(primaryMovieLib.collectionType)
                                .drop(1) // Skip "Tout"
                        }
                        ShelfHeader(
                            title = "Vues rapides · ${primaryMovieLib.name}",
                            eyebrow = "TRI INTELLIGENT 2.0"
                        )
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(presets, key = { it.id }) { preset ->
                                KinoFilterChip(
                                    label = preset.label,
                                    selected = false,
                                    leadingIcon = Icons.Rounded.AutoAwesome,
                                    onClick = {
                                        onOpenLibraryWithPreset(
                                            primaryMovieLib.id,
                                            primaryMovieLib.collectionType,
                                            primaryMovieLib.name,
                                            preset.state
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // 4. Latest per Library (adapts card proportions to each media type!)
                items(feed.latestByLibrary, key = { "shelf_${it.library.id}" }) { shelf ->
                    val ct = shelf.library.collectionType?.lowercase()
                    ShelfHeader(title = "Récents · ${shelf.library.name}")
                    Spacer(Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                        horizontalArrangement = Arrangement.spacedBy(KinoMetrics.CardSpacing)
                    ) {
                        items(shelf.items, key = { "${shelf.library.id}_${it.id}" }) { media ->
                            when (ct) {
                                "music" -> KinoSquareCard(
                                    item = media,
                                    imageUrl = repository.resolveImageUrl(session, media, "Primary", 420),
                                    onClick = { onOpenItem(media) },
                                    onFocused = { pendingStageItem = media }
                                )
                                "photos", "homevideos" -> KinoWideCard(
                                    item = media,
                                    imageUrl = repository.resolveImageUrl(session, media, "Primary", 640),
                                    onClick = { onOpenItem(media) },
                                    onFocused = { pendingStageItem = media },
                                    width = 248.dp
                                )
                                else -> KinoPosterCard(
                                    item = media,
                                    imageUrl = repository.resolveImageUrl(session, media, "Primary", 420),
                                    onClick = { onOpenItem(media) },
                                    onFocused = { pendingStageItem = media }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStageSection(
    item: BaseItemDto,
    logoUrl: String,
    onPlay: () -> Unit,
    onDetails: () -> Unit
) {
    val badges = remember(item.id) { MediaFilterEngine.extractTechSpecs(item) }
    val metaLine = buildList {
        item.productionYear?.let { add(it.toString()) }
        TicksConverter.formatDuration(item.runTimeTicks).takeIf { it.isNotBlank() }?.let { add(it) }
        item.officialRating?.takeIf { it.isNotBlank() }?.let { add(it) }
        item.communityRating?.let { add("★ ${"%.1f".format(it)}") }
        item.genres.take(2).takeIf { it.isNotEmpty() }?.let { add(it.joinToString(" · ")) }
    }.joinToString("   ·   ")

    val remaining = TicksConverter.formatRemaining(item.runTimeTicks, item.userData?.playbackPositionTicks)
    val playLabel = if (item.playedFraction > 0.01f && remaining.isNotBlank()) {
        "Reprendre  ·  $remaining"
    } else {
        "Lecture"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = KinoMetrics.HorizontalMargin,
                end = KinoMetrics.HorizontalMargin,
                top = 42.dp
            )
    ) {
        if (item.type == "Episode" && !item.seriesName.isNullOrBlank()) {
            Text(
                text = item.seriesName.uppercase(),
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
                modifier = Modifier
                    .height(74.dp)
                    .width(380.dp)
            )
        } else {
            Text(
                text = item.name,
                style = KinoTheme.typography.displayHero,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(560.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        if (metaLine.isNotBlank()) {
            Text(text = metaLine, style = KinoTheme.typography.metaLine)
            Spacer(Modifier.height(10.dp))
        }

        if (badges.isNotEmpty()) {
            TechBadgeRow(badges = badges)
            Spacer(Modifier.height(12.dp))
        }

        if (!item.overview.isNullOrBlank()) {
            Text(
                text = item.overview,
                style = KinoTheme.typography.bodyOverview,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(540.dp)
            )
            Spacer(Modifier.height(18.dp))
        } else {
            Spacer(Modifier.height(10.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KinoPillButton(
                label = playLabel,
                icon = Icons.Rounded.PlayArrow,
                emphasized = true,
                onClick = onPlay
            )
            KinoPillButton(
                label = "Détails",
                icon = Icons.Rounded.Info,
                onClick = onDetails
            )
        }
    }
}

@Composable
private fun ShelfHeader(
    title: String,
    eyebrow: String? = null
) {
    Column(modifier = Modifier.padding(horizontal = KinoMetrics.HorizontalMargin)) {
        if (!eyebrow.isNullOrBlank()) {
            Text(
                text = eyebrow,
                style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass)
            )
            Spacer(Modifier.height(2.dp))
        }
        Text(text = title, style = KinoTheme.typography.headlineSection)
    }
}
