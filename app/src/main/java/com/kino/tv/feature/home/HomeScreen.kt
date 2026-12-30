package com.kino.tv.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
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
import com.kino.tv.core.designsystem.components.ProvideHorizontalRowAnchor
import com.kino.tv.core.designsystem.components.TechBadgeRow
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.LibraryFilterState
import com.kino.tv.core.domain.MediaFilterEngine
import com.kino.tv.core.domain.TicksConverter
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Kino Home Screen — 60 FPS Split-Stage Architecture:
 * - Isolated `StateFlow<BaseItemDto?>` drives the pinned upper Living Stage & Backdrop so
 *   gliding across rows NEVER recomposes the LazyColumn or LazyRows below!
 * - Every LazyRow has `.focusRestorer().focusGroup()` + horizontal-only optical anchor.
 * - Deterministic initial focus lands cleanly on the first card when loaded.
 */
@OptIn(ExperimentalComposeUiApi::class)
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
            modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)
        ) {
            Text(text = "Chargement de la salle...", style = KinoTheme.typography.metaLine)
        }
        return
    }

    if (feed == null) {
        val retryFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { retryFocus.requestFocus() } }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = error ?: "Impossible de charger l'accueil Jellyfin.",
                    style = KinoTheme.typography.bodyOverview
                )
                Spacer(Modifier.height(16.dp))
                KinoPillButton(
                    label = "Réessayer",
                    emphasized = true,
                    onClick = onRetry,
                    modifier = Modifier.focusRequester(retryFocus)
                )
            }
        }
        return
    }

    val initialHero = remember(feed) {
        feed.heroItems.firstOrNull()
            ?: feed.resumeItems.firstOrNull()
            ?: feed.latestByLibrary.firstOrNull()?.items?.firstOrNull()
    }
    val focusedItemFlow = remember(feed) { MutableStateFlow(initialHero) }
    val firstRowFocus = remember(feed) { FocusRequester() }

    LaunchedEffect(feed) {
        runCatching { firstRowFocus.requestFocus() }
    }

    Box(modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)) {
        // Isolated backdrop layer: only THIS subtree recomposes when focused card changes
        HomeStageBackdropLayer(
            session = session,
            repository = repository,
            focusedItemFlow = focusedItemFlow,
            initialItem = initialHero,
            modifier = Modifier
                .fillMaxWidth()
                .height(370.dp)
                .align(Alignment.TopCenter)
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed upper Living Hero Stage (never jumps off-screen when browsing rows)
            HomeStageMetadataOverlay(
                session = session,
                repository = repository,
                focusedItemFlow = focusedItemFlow,
                initialItem = initialHero,
                onPlay = onPlayItem,
                onDetails = onOpenItem,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
            )

            // Scrollable horizontal media rails (zero recomposition on backdrop updates!)
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 44.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                var assignedInitialFocus = false

                if (feed.resumeItems.isNotEmpty()) {
                    val useInitial = !assignedInitialFocus
                    assignedInitialFocus = true
                    item(key = "row_resume") {
                        ShelfHeader(title = "Reprendre la lecture")
                        Spacer(Modifier.height(10.dp))
                        ProvideHorizontalRowAnchor(0.05f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                                horizontalArrangement = Arrangement.spacedBy(KinoMetrics.CardSpacing),
                                modifier = Modifier.focusRestorer().focusGroup()
                            ) {
                                itemsIndexed(feed.resumeItems, key = { _, it -> "res_${it.id}" }) { idx, item ->
                                    val url = remember(item.id) { repository.resolveImageUrl(session, item, "Backdrop", 480) }
                                    KinoWideCard(
                                        item = item,
                                        imageUrl = url,
                                        onClick = { onPlayItem(item) },
                                        onFocused = { focusedItemFlow.value = item },
                                        modifier = if (useInitial && idx == 0) Modifier.focusRequester(firstRowFocus) else Modifier
                                    )
                                }
                            }
                        }
                    }
                }

                if (feed.nextUpItems.isNotEmpty()) {
                    val useInitial = !assignedInitialFocus
                    assignedInitialFocus = true
                    item(key = "row_next_up") {
                        ShelfHeader(title = "À suivre")
                        Spacer(Modifier.height(10.dp))
                        ProvideHorizontalRowAnchor(0.05f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                                horizontalArrangement = Arrangement.spacedBy(KinoMetrics.CardSpacing),
                                modifier = Modifier.focusRestorer().focusGroup()
                            ) {
                                itemsIndexed(feed.nextUpItems, key = { _, it -> "nxt_${it.id}" }) { idx, ep ->
                                    val url = remember(ep.id) { repository.resolveImageUrl(session, ep, "Backdrop", 480) }
                                    KinoWideCard(
                                        item = ep,
                                        imageUrl = url,
                                        onClick = { onPlayItem(ep) },
                                        onFocused = { focusedItemFlow.value = ep },
                                        modifier = if (useInitial && idx == 0) Modifier.focusRequester(firstRowFocus) else Modifier
                                    )
                                }
                            }
                        }
                    }
                }

                // Latest per Library
                items(feed.latestByLibrary, key = { "shelf_${it.library.id}" }) { shelf ->
                    val ct = shelf.library.collectionType?.lowercase()
                    val useInitial = !assignedInitialFocus && shelf == feed.latestByLibrary.firstOrNull()
                    if (useInitial) assignedInitialFocus = true

                    ShelfHeader(title = "Récents · ${shelf.library.name}")
                    Spacer(Modifier.height(10.dp))
                    ProvideHorizontalRowAnchor(0.05f) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                            horizontalArrangement = Arrangement.spacedBy(KinoMetrics.CardSpacing),
                            modifier = Modifier.focusRestorer().focusGroup()
                        ) {
                            itemsIndexed(shelf.items, key = { _, it -> "${shelf.library.id}_${it.id}" }) { idx, media ->
                                val mod = if (useInitial && idx == 0) Modifier.focusRequester(firstRowFocus) else Modifier
                                when (ct) {
                                    "music" -> {
                                        val url = remember(media.id) { repository.resolveImageUrl(session, media, "Primary", 320) }
                                        KinoSquareCard(
                                            item = media,
                                            imageUrl = url,
                                            onClick = { onOpenItem(media) },
                                            onFocused = { focusedItemFlow.value = media },
                                            modifier = mod
                                        )
                                    }
                                    "photos", "homevideos" -> {
                                        val url = remember(media.id) { repository.resolveImageUrl(session, media, "Primary", 480) }
                                        KinoWideCard(
                                            item = media,
                                            imageUrl = url,
                                            onClick = { onOpenItem(media) },
                                            onFocused = { focusedItemFlow.value = media },
                                            width = 240.dp,
                                            modifier = mod
                                        )
                                    }
                                    else -> {
                                        val url = remember(media.id) { repository.resolveImageUrl(session, media, "Primary", 300) }
                                        KinoPosterCard(
                                            item = media,
                                            imageUrl = url,
                                            onClick = { onOpenItem(media) },
                                            onFocused = { focusedItemFlow.value = media },
                                            modifier = mod
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Smart 2.0 Quick-Filter Shortcuts
                val primaryMovieLib = feed.libraries.firstOrNull {
                    it.collectionType.equals("movies", true)
                } ?: feed.libraries.firstOrNull()
                if (primaryMovieLib != null) {
                    item(key = "row_smart_shortcuts") {
                        val presets = remember(primaryMovieLib.collectionType) {
                            MediaFilterEngine.presetsForCollection(primaryMovieLib.collectionType).drop(1)
                        }
                        ShelfHeader(
                            title = "Vues rapides · ${primaryMovieLib.name}",
                            eyebrow = "TRI INTELLIGENT 2.0"
                        )
                        Spacer(Modifier.height(10.dp))
                        ProvideHorizontalRowAnchor(0.05f) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.focusRestorer().focusGroup()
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
                }
            }
        }
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun HomeStageBackdropLayer(
    session: KinoSession,
    repository: MediaRepository,
    focusedItemFlow: StateFlow<BaseItemDto?>,
    initialItem: BaseItemDto?,
    modifier: Modifier = Modifier
) {
    val debouncedFlow = remember(focusedItemFlow) {
        focusedItemFlow.debounce(320L).distinctUntilChanged { a, b -> a?.id == b?.id }
    }
    val item by debouncedFlow.collectAsState(initial = initialItem)
    val backdropUrl = remember(item?.id) {
        item?.let { repository.resolveImageUrl(session, it, "Backdrop", 960) }.orEmpty()
    }
    KinoAmbientBackdrop(
        imageUrl = backdropUrl,
        blurHash = item?.backdropBlurHash ?: item?.primaryBlurHash,
        modifier = modifier
    )
}

@OptIn(FlowPreview::class)
@Composable
private fun HomeStageMetadataOverlay(
    session: KinoSession,
    repository: MediaRepository,
    focusedItemFlow: StateFlow<BaseItemDto?>,
    initialItem: BaseItemDto?,
    onPlay: (BaseItemDto) -> Unit,
    onDetails: (BaseItemDto) -> Unit,
    modifier: Modifier = Modifier
) {
    val debouncedFlow = remember(focusedItemFlow) {
        focusedItemFlow.debounce(180L).distinctUntilChanged { a, b -> a?.id == b?.id }
    }
    val item by debouncedFlow.collectAsState(initial = initialItem)
    val current = item ?: return

    val logoUrl = remember(current.id) { repository.resolveImageUrl(session, current, "Logo", 540) }
    val badges = remember(current.id) { MediaFilterEngine.extractTechSpecs(current) }
    val metaLine = remember(current.id) {
        buildList {
            current.productionYear?.let { add(it.toString()) }
            TicksConverter.formatDuration(current.runTimeTicks).takeIf { it.isNotBlank() }?.let { add(it) }
            current.officialRating?.takeIf { it.isNotBlank() }?.let { add(it) }
            current.communityRating?.let { add("★ ${"%.1f".format(it)}") }
            current.genres.take(2).takeIf { it.isNotEmpty() }?.let { add(it.joinToString(" · ")) }
        }.joinToString("   ·   ")
    }
    val remaining = remember(current.id, current.userData?.playbackPositionTicks) {
        TicksConverter.formatRemaining(current.runTimeTicks, current.userData?.playbackPositionTicks)
    }
    val playLabel = if (current.playedFraction > 0.01f && remaining.isNotBlank()) {
        "Reprendre · $remaining"
    } else {
        "Lecture"
    }

    Column(
        verticalArrangement = Arrangement.Bottom,
        modifier = modifier
            .padding(
                start = KinoMetrics.HorizontalMargin,
                end = KinoMetrics.HorizontalMargin,
                top = 20.dp,
                bottom = 14.dp
            )
    ) {
        if (current.type == "Episode" && !current.seriesName.isNullOrBlank()) {
            Text(
                text = current.seriesName.uppercase(),
                style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass)
            )
            Spacer(Modifier.height(4.dp))
        }

        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = current.name,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
                modifier = Modifier.height(58.dp).width(340.dp)
            )
        } else {
            Text(
                text = current.name,
                style = KinoTheme.typography.displayHero,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(620.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (metaLine.isNotBlank()) {
                Text(text = metaLine, style = KinoTheme.typography.metaLine)
            }
            if (badges.isNotEmpty()) {
                TechBadgeRow(badges = badges)
            }
        }

        if (!current.overview.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = current.overview,
                style = KinoTheme.typography.bodyOverview,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(560.dp)
            )
        }

        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KinoPillButton(
                label = playLabel,
                icon = Icons.Rounded.PlayArrow,
                emphasized = true,
                onClick = { onPlay(current) }
            )
            KinoPillButton(
                label = "Détails",
                icon = Icons.Rounded.Info,
                onClick = { onDetails(current) }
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
