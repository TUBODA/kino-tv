package com.kino.tv.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.network.model.BaseItemDto

data class NavDestinationItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val collectionType: String? = null
)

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
 * Slim 68dp collapsible left navigation rail that stays out of the cinema frame until focused,
 * then smoothly expands to 236dp with full labels and optional Now-Playing music indicator.
 */
@Composable
fun KinoCollapsibleNavRail(
    libraries: List<BaseItemDto>,
    activeDestinationId: String,
    username: String,
    nowPlayingTrackTitle: String?,
    onSelectSearch: () -> Unit,
    onSelectHome: () -> Unit,
    onSelectLibrary: (BaseItemDto) -> Unit,
    onSelectNowPlaying: () -> Unit,
    onSelectSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var railHasFocus by remember { mutableStateOf(false) }
    val width by animateDpAsState(
        targetValue = if (railHasFocus) KinoMetrics.RailExpandedWidth else KinoMetrics.RailCollapsedWidth,
        animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
        label = "rail_width"
    )

    Column(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .background(if (railHasFocus) KinoPalette.Surface1.copy(alpha = 0.96f) else KinoPalette.Canvas.copy(alpha = 0.88f))
            .onFocusChanged { railHasFocus = it.hasFocus }
            .padding(vertical = 26.dp, horizontal = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    text = "K",
                    style = KinoTheme.typography.headlineSection.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                )
                AnimatedVisibility(
                    visible = railHasFocus,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(100))
                ) {
                    Text(
                        text = "INO",
                        style = KinoTheme.typography.headlineSection.copy(
                            fontWeight = FontWeight.Light,
                            fontSize = 20.sp,
                            letterSpacing = 2.sp
                        )
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            RailEntry(
                icon = Icons.Rounded.Search,
                label = "Rechercher",
                selected = activeDestinationId == "search",
                expanded = railHasFocus,
                onClick = onSelectSearch
            )
            RailEntry(
                icon = Icons.Rounded.Home,
                label = "Accueil",
                selected = activeDestinationId == "home",
                expanded = railHasFocus,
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
                    expanded = railHasFocus,
                    onClick = { onSelectLibrary(lib) }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!nowPlayingTrackTitle.isNullOrBlank()) {
                RailEntry(
                    icon = Icons.Rounded.Equalizer,
                    label = nowPlayingTrackTitle,
                    selected = activeDestinationId == "now_playing",
                    expanded = railHasFocus,
                    accentIcon = true,
                    onClick = onSelectNowPlaying
                )
            }
            RailEntry(
                icon = Icons.Rounded.Settings,
                label = username.ifBlank { "Réglages" },
                selected = activeDestinationId == "settings",
                expanded = railHasFocus,
                onClick = onSelectSettings
            )
        }
    }
}

@Composable
private fun RailEntry(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    accentIcon: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }

    val bg = when {
        isFocused -> KinoPalette.FocusSurface
        selected -> KinoPalette.Surface2
        else -> Color.Transparent
    }
    val tint = when {
        isFocused -> KinoPalette.OnFocusSurface
        accentIcon -> KinoPalette.Brass
        selected -> KinoPalette.InkPrimary
        else -> KinoPalette.InkSecondary
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
            .padding(horizontal = 10.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(24.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
            if (selected && !expanded && !isFocused) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(KinoPalette.Brass)
                )
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(90))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(14.dp))
                Text(
                    text = label,
                    style = KinoTheme.typography.titleCard.copy(
                        color = tint,
                        fontWeight = if (selected || isFocused) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
