package com.kino.tv.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.designsystem.components.KinoFilterChip
import com.kino.tv.core.designsystem.components.KinoPillButton
import com.kino.tv.core.designsystem.components.KinoPosterCard
import com.kino.tv.core.designsystem.components.KinoSquareCard
import com.kino.tv.core.designsystem.components.KinoWideCard
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.DecadeFilter
import com.kino.tv.core.domain.DurationBucket
import com.kino.tv.core.domain.LibraryFilterState
import com.kino.tv.core.domain.MediaFilterEngine
import com.kino.tv.core.domain.QualityFacet
import com.kino.tv.core.domain.SavedLibraryView
import com.kino.tv.core.domain.SortField
import com.kino.tv.core.domain.WatchStatusFilter
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.core.network.model.Filters2Response
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Kino's Signature 2.0 Library Explorer:
 * - Sticky top control ribbon: 1-click Smart Presets + Pinned Custom Views + Quick Sort Cycle + Facet Drawer trigger
 * - Slide-over live Facet Drawer on the right (never rips you out of the grid with a modal!)
 * - Slim vertical A–Z Jump Rail when sorted alphabetically
 */
@Composable
fun LibraryScreen(
    session: KinoSession,
    repository: MediaRepository,
    libraryId: String,
    libraryTitle: String,
    collectionType: String?,
    initialFilterState: LibraryFilterState,
    savedViews: List<SavedLibraryView>,
    onSaveCustomView: (SavedLibraryView) -> Unit,
    onOpenPhotoList: (List<BaseItemDto>, Int) -> Unit,
    onOpenItem: (BaseItemDto) -> Unit
) {
    val scope = rememberCoroutineScope()
    var filterState by remember(libraryId, initialFilterState) { mutableStateOf(initialFilterState) }
    var availableFilters by remember(libraryId) { mutableStateOf(Filters2Response()) }
    var items by remember(libraryId) { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var totalCount by remember(libraryId) { mutableStateOf(0) }
    var isLoading by remember(libraryId) { mutableStateOf(true) }
    var isFacetDrawerOpen by remember { mutableStateOf(false) }

    val builtInPresets = remember(collectionType) {
        MediaFilterEngine.presetsForCollection(collectionType)
    }
    val pinnedForLibrary = remember(savedViews, libraryId) {
        savedViews.filter { it.libraryId == libraryId }
    }

    LaunchedEffect(libraryId) {
        availableFilters = repository.loadLibraryFilters(session, libraryId)
    }

    LaunchedEffect(libraryId, filterState) {
        isLoading = true
        runCatching {
            repository.queryLibrary(
                session = session,
                libraryId = libraryId,
                collectionType = collectionType,
                filterState = filterState
            )
        }.onSuccess { page ->
            items = page.items
            totalCount = page.totalCount
        }
        isLoading = false
    }

    val ct = collectionType?.lowercase()
    val columns = when (ct) {
        "photos", "homevideos" -> if (isFacetDrawerOpen) 2 else 3
        "music" -> if (isFacetDrawerOpen) 3 else 5
        else -> if (isFacetDrawerOpen) 4 else 5
    }

    Box(modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Main Library Column
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // Header + Live Item Count
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = KinoMetrics.HorizontalMargin,
                            end = 28.dp,
                            top = KinoMetrics.TopSafeMargin,
                            bottom = 14.dp
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(text = libraryTitle, style = KinoTheme.typography.displayScreen)
                        Text(
                            text = if (isLoading) "…" else "$totalCount titres",
                            style = KinoTheme.typography.techSpec.copy(
                                color = KinoPalette.InkMuted,
                                fontSize = 12.sp
                            ),
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }

                    if (!filterState.startsWithLetter.isNullOrBlank()) {
                        KinoFilterChip(
                            label = "Lettre : ${filterState.startsWithLetter} ×",
                            selected = true,
                            onClick = { filterState = filterState.copy(startsWithLetter = null) }
                        )
                    }
                }

                // Sticky 1-click Control Ribbon (Presets + Custom Views + Sort + Facet Drawer)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = KinoMetrics.HorizontalMargin),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Facet Drawer trigger (front & center for instant D-pad access)
                    item(key = "btn_facets") {
                        KinoFilterChip(
                            label = "Filtres",
                            selected = isFacetDrawerOpen || filterState.activeFilterCount > 0,
                            leadingIcon = Icons.Rounded.FilterList,
                            countBadge = filterState.activeFilterCount.takeIf { it > 0 },
                            onClick = { isFacetDrawerOpen = !isFacetDrawerOpen }
                        )
                    }

                    // Sort Field Cycle Pill
                    item(key = "btn_sort_field") {
                        KinoFilterChip(
                            label = "Tri : ${filterState.sortField.label}",
                            selected = true,
                            leadingIcon = Icons.Rounded.SwapVert,
                            onClick = {
                                val all = SortField.entries
                                val next = all[(all.indexOf(filterState.sortField) + 1) % all.size]
                                filterState = filterState.copy(
                                    sortField = next,
                                    sortAscending = next.defaultAscending,
                                    startsWithLetter = if (next == SortField.SORT_NAME) filterState.startsWithLetter else null
                                )
                            }
                        )
                    }

                    // Sort Order Asc/Desc Toggle
                    item(key = "btn_sort_order") {
                        KinoFilterChip(
                            label = if (filterState.sortAscending) "Croissant" else "Décroissant",
                            selected = false,
                            leadingIcon = if (filterState.sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            onClick = { filterState = filterState.copy(sortAscending = !filterState.sortAscending) }
                        )
                    }

                    // Built-in Smart Presets
                    items(builtInPresets, key = { "preset_${it.id}" }) { preset ->
                        KinoFilterChip(
                            label = preset.label,
                            selected = filterState == preset.state,
                            onClick = { filterState = preset.state }
                        )
                    }

                    // User's Pinned Custom Views
                    items(pinnedForLibrary, key = { "saved_${it.id}" }) { saved ->
                        KinoFilterChip(
                            label = saved.label,
                            selected = filterState == saved.state,
                            leadingIcon = Icons.Rounded.Star,
                            onClick = { filterState = saved.state }
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Results Grid
                if (!isLoading && items.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Aucun média ne correspond à ces critères.",
                                style = KinoTheme.typography.headlineSection
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Essaie d'alléger un filtre dans le panneau latéral.",
                                style = KinoTheme.typography.bodyOverview
                            )
                            Spacer(Modifier.height(18.dp))
                            KinoPillButton(
                                label = "Réinitialiser les filtres",
                                emphasized = true,
                                onClick = { filterState = LibraryFilterState() }
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(
                            start = KinoMetrics.HorizontalMargin,
                            end = 24.dp,
                            top = 6.dp,
                            bottom = 48.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items, key = { it.id }) { media ->
                            when (ct) {
                                "music" -> KinoSquareCard(
                                    item = media,
                                    imageUrl = repository.resolveImageUrl(session, media, "Primary", 420),
                                    onClick = { onOpenItem(media) }
                                )
                                "photos", "homevideos" -> KinoWideCard(
                                    item = media,
                                    imageUrl = repository.resolveImageUrl(session, media, "Primary", 640),
                                    onClick = {
                                        if (media.type == "Photo") {
                                            val photosOnly = items.filter { it.type == "Photo" }
                                            val idx = photosOnly.indexOfFirst { it.id == media.id }.coerceAtLeast(0)
                                            onOpenPhotoList(photosOnly, idx)
                                        } else {
                                            onOpenItem(media)
                                        }
                                    },
                                    width = 270.dp
                                )
                                else -> KinoPosterCard(
                                    item = media,
                                    imageUrl = repository.resolveImageUrl(session, media, "Primary", 420),
                                    onClick = { onOpenItem(media) }
                                )
                            }
                        }
                    }
                }
            }

            // A–Z Quick Jump Rail when sorting alphabetically and drawer is closed
            if (!isFacetDrawerOpen && filterState.sortField == SortField.SORT_NAME) {
                AlphaJumpRail(
                    selectedLetter = filterState.startsWithLetter,
                    onSelectLetter = { letter ->
                        filterState = filterState.copy(
                            startsWithLetter = if (filterState.startsWithLetter == letter) null else letter
                        )
                    }
                )
            }

            // Slide-Over Live Facet Drawer (Right Hand 348dp Panel)
            AnimatedVisibility(
                visible = isFacetDrawerOpen,
                enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
            ) {
                FacetDrawerPanel(
                    state = filterState,
                    availableGenres = availableFilters.genres,
                    collectionType = collectionType,
                    onStateChange = { filterState = it },
                    onPinCurrentView = {
                        scope.launch {
                            val label = buildCustomViewLabel(filterState)
                            onSaveCustomView(
                                SavedLibraryView(
                                    id = UUID.randomUUID().toString(),
                                    libraryId = libraryId,
                                    label = label,
                                    state = filterState
                                )
                            )
                        }
                    },
                    onReset = { filterState = LibraryFilterState() },
                    onClose = { isFacetDrawerOpen = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FacetDrawerPanel(
    state: LibraryFilterState,
    availableGenres: List<String>,
    collectionType: String?,
    onStateChange: (LibraryFilterState) -> Unit,
    onPinCurrentView: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    val isVideoLib = collectionType?.lowercase() in listOf("movies", "tvshows", null, "")

    Column(
        modifier = Modifier
            .width(352.dp)
            .fillMaxHeight()
            .background(KinoPalette.Surface1)
            .border(1.dp, KinoPalette.HairlineSubtle)
            .padding(horizontal = 22.dp, vertical = 24.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Text(text = "TRI & FACETTES", style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass))
                Text(text = "Affinage en direct", style = KinoTheme.typography.headlineSection)
            }
            KinoFilterChip(
                label = "Fermer",
                selected = false,
                leadingIcon = Icons.Rounded.Close,
                onClick = onClose
            )
        }

        Spacer(Modifier.height(16.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.weight(1f)
        ) {
            // 1. Watch Status
            item {
                FacetGroupTitle("STATUT DE VISIONNAGE")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WatchStatusFilter.entries.forEach { ws ->
                        KinoFilterChip(
                            label = ws.label,
                            selected = state.watchStatus == ws,
                            onClick = { onStateChange(state.copy(watchStatus = ws)) }
                        )
                    }
                }
            }

            // 2. Technical Video/Audio Facets
            if (isVideoLib) {
                item {
                    FacetGroupTitle("QUALITÉ & TECHNIQUE")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QualityFacet.entries.forEach { q ->
                            val selected = q in state.qualityFacets
                            KinoFilterChip(
                                label = q.label,
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) state.qualityFacets - q else state.qualityFacets + q
                                    onStateChange(state.copy(qualityFacets = updated))
                                }
                            )
                        }
                    }
                }

                // 3. Duration Buckets
                item {
                    FacetGroupTitle("DURÉE")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DurationBucket.entries.forEach { bucket ->
                            KinoFilterChip(
                                label = bucket.label,
                                selected = state.durationBucket == bucket,
                                onClick = { onStateChange(state.copy(durationBucket = bucket)) }
                            )
                        }
                    }
                }

                // 4. Audio Languages
                item {
                    FacetGroupTitle("LANGUE AUDIO")
                    val langs = listOf("fr" to "Français", "en" to "Anglais", "ja" to "Japonais", "es" to "Espagnol", "de" to "Allemand")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        langs.forEach { (code, label) ->
                            val selected = code in state.audioLanguages
                            KinoFilterChip(
                                label = label,
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) state.audioLanguages - code else state.audioLanguages + code
                                    onStateChange(state.copy(audioLanguages = updated))
                                }
                            )
                        }
                    }
                }
            }

            // 5. Decades
            item {
                FacetGroupTitle("ÉPOQUE")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DecadeFilter.entries.forEach { dec ->
                        KinoFilterChip(
                            label = dec.label,
                            selected = state.decade == dec,
                            onClick = { onStateChange(state.copy(decade = dec)) }
                        )
                    }
                }
            }

            // 6. Minimum Rating
            item {
                FacetGroupTitle("NOTE MINIMALE")
                val thresholds = listOf(null to "Toutes", 7.0 to "★ 7+", 8.0 to "★ 8+", 8.5 to "★ 8.5+")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    thresholds.forEach { (value, label) ->
                        KinoFilterChip(
                            label = label,
                            selected = state.minRating == value,
                            onClick = { onStateChange(state.copy(minRating = value)) }
                        )
                    }
                }
            }

            // 7. Dynamic Jellyfin Genres (/Items/Filters2)
            if (availableGenres.isNotEmpty()) {
                item {
                    FacetGroupTitle("GENRES")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableGenres.take(18).forEach { genre ->
                            val selected = genre in state.genres
                            KinoFilterChip(
                                label = genre,
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) state.genres - genre else state.genres + genre
                                    onStateChange(state.copy(genres = updated))
                                }
                            )
                        }
                    }
                }
            }

            // 8. BoxSet Saga Grouping
            if (isVideoLib) {
                item {
                    FacetGroupTitle("COLLECTIONS")
                    KinoFilterChip(
                        label = if (state.collapseBoxSets) "Sagas regroupées : Oui" else "Sagas regroupées : Non",
                        selected = state.collapseBoxSets,
                        onClick = { onStateChange(state.copy(collapseBoxSets = !state.collapseBoxSets)) }
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            KinoPillButton(
                label = "Épingler",
                icon = Icons.Rounded.BookmarkAdd,
                emphasized = true,
                onClick = onPinCurrentView,
                modifier = Modifier.weight(1f)
            )
            KinoPillButton(
                label = "Reset",
                icon = Icons.Rounded.RestartAlt,
                onClick = onReset
            )
        }
    }
}

@Composable
private fun FacetGroupTitle(label: String) {
    Text(
        text = label,
        style = KinoTheme.typography.eyebrow,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun AlphaJumpRail(
    selectedLetter: String?,
    onSelectLetter: (String) -> Unit
) {
    val letters = remember { listOf("#") + ('A'..'Z').map { it.toString() } }
    LazyColumn(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        contentPadding = PaddingValues(vertical = 24.dp),
        modifier = Modifier
            .width(34.dp)
            .fillMaxHeight()
            .background(KinoPalette.Canvas)
    ) {
        items(letters, key = { it }) { letter ->
            var focused by remember { mutableStateOf(false) }
            val active = selectedLetter == letter
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(24.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        when {
                            focused -> KinoPalette.FocusSurface
                            active -> KinoPalette.BrassWash
                            else -> Color.Transparent
                        }
                    )
                    .onFocusChanged { focused = it.isFocused }
                    .clickable { onSelectLetter(letter) }
                    .focusable()
            ) {
                Text(
                    text = letter,
                    style = KinoTheme.typography.techSpec.copy(
                        fontSize = 10.sp,
                        fontWeight = if (active || focused) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            focused -> KinoPalette.OnFocusSurface
                            active -> KinoPalette.Brass
                            else -> KinoPalette.InkMuted
                        }
                    )
                )
            }
        }
    }
}

private fun buildCustomViewLabel(state: LibraryFilterState): String {
    val parts = buildList {
        if (state.watchStatus != WatchStatusFilter.ALL) add(state.watchStatus.label)
        state.genres.firstOrNull()?.let { add(it) }
        state.qualityFacets.firstOrNull()?.let { add(it.label) }
        if (state.durationBucket != DurationBucket.ANY) add(state.durationBucket.label)
        if (state.decade != DecadeFilter.ANY) add(state.decade.label)
        if (state.minRating != null) add("★${state.minRating}+")
    }
    return if (parts.isEmpty()) "Tri ${state.sortField.label}" else parts.take(2).joinToString(" · ")
}
