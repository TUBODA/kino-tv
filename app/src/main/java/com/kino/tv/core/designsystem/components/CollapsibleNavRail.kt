package com.kino.tv.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.network.model.BaseItemDto

fun iconForCollectionType(collectionType: String?): ImageVector = when (collectionType?.lowercase()) {
    "movies" -> Icons.Rounded.Movie
    "tvshows" -> Icons.Rounded.Tv
    "music" -> Icons.Rounded.Album
    "photos", "homevideos" -> Icons.Rounded.PhotoLibrary
    "books" -> Icons.Rounded.AutoStories
    "livetv" -> Icons.Rounded.LiveTv
    else -> Icons.Rounded.CollectionsBookmark
}

/**
 * Floating Overlay Left Navigation Rail (never resizes or re-measures the main screen behind it!).
 * - Uses single-focus-target `KinoTvSurface` entries (zero double-press bugs)
 * - Uses `focusGroup()` + `focusRestorer()` so returning to the rail remembers the active item
 * - Explicit `right = contentFocusRequester` guarantees pressing RIGHT always snaps cleanly into content
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun KinoCollapsibleNavRail(
    libraries: List<BaseItemDto>,
    activeDestinationId: String,
    username: String,
    nowPlayingTrackTitle: String?,
    expanded: Boolean,
    onRailFocusChanged: (Boolean) -> Unit,
    railFocusRequester: FocusRequester,
    contentFocusRequester: FocusRequester,
    onSelectSearch: () -> Unit,
    onSelectHome: () -> Unit,
    onSelectLibrary: (BaseItemDto) -> Unit,
    onSelectNowPlaying: () -> Unit,
    onSelectSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val railWidth = if (expanded) KinoMetrics.RailExpandedWidth else KinoMetrics.RailCollapsedWidth

    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(if (expanded) KinoPalette.Surface1 else KinoPalette.Canvas)
            .focusRequester(railFocusRequester)
            .focusRestorer()
            .focusGroup()
            .onFocusChanged { onRailFocusChanged(it.hasFocus) }
            .focusProperties {
                right = contentFocusRequester
            }
            .padding(vertical = 24.dp, horizontal = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            // Minimal geometric Kino mark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(20.dp)
                        .background(KinoPalette.Brass)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (expanded) "KINO" else "K",
                    style = KinoTheme.typography.headlineSection.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        letterSpacing = if (expanded) 2.5.sp else 0.sp
                    ),
                    maxLines = 1
                )
            }

            Spacer(Modifier.height(12.dp))

            RailEntry(
                icon = Icons.Rounded.Search,
                label = "Rechercher",
                selected = activeDestinationId == "search",
                expanded = expanded,
                onClick = onSelectSearch
            )
            RailEntry(
                icon = Icons.Rounded.Home,
                label = "Accueil",
                selected = activeDestinationId == "home",
                expanded = expanded,
                onClick = onSelectHome
            )

            if (libraries.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 8.dp, horizontal = 10.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(KinoPalette.HairlineSubtle)
                )
            }

            libraries.forEach { lib ->
                RailEntry(
                    icon = iconForCollectionType(lib.collectionType),
                    label = lib.name,
                    selected = activeDestinationId == lib.id,
                    expanded = expanded,
                    onClick = { onSelectLibrary(lib) }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!nowPlayingTrackTitle.isNullOrBlank()) {
                RailEntry(
                    icon = Icons.Rounded.Equalizer,
                    label = nowPlayingTrackTitle,
                    selected = activeDestinationId == "now_playing",
                    expanded = expanded,
                    accentIcon = true,
                    onClick = onSelectNowPlaying
                )
            }
            RailEntry(
                icon = Icons.Rounded.Settings,
                label = username.ifBlank { "Réglages" },
                selected = activeDestinationId == "settings",
                expanded = expanded,
                onClick = onSelectSettings
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RailEntry(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    accentIcon: Boolean = false
) {
    val shape = RoundedCornerShape(8.dp)
    KinoTvSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = shape,
        containerColor = if (selected) KinoPalette.Surface2 else Color.Transparent,
        focusedContainerColor = KinoPalette.FocusSurface,
        contentColor = when {
            accentIcon -> KinoPalette.Brass
            selected -> KinoPalette.InkPrimary
            else -> KinoPalette.InkSecondary
        },
        focusedContentColor = KinoPalette.OnFocusSurface,
        borderColor = Color.Transparent,
        focusedBorderColor = Color.Transparent,
        borderWidth = 0.dp,
        focusedBorderWidth = 0.dp,
        focusedScale = 1.02f
    ) {
        val tint = LocalContentColor.current
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 12.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
                if (selected && !expanded) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(KinoPalette.Brass)
                    )
                }
            }
            if (expanded) {
                Spacer(Modifier.width(14.dp))
                Text(
                    text = label,
                    style = KinoTheme.typography.titleCard.copy(
                        color = tint,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
