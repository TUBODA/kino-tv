package com.kino.tv.feature.search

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.designsystem.components.KinoPosterCard
import com.kino.tv.core.designsystem.components.KinoSquareCard
import com.kino.tv.core.designsystem.components.KinoWideCard
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.feature.auth.KinoTextField
import kotlinx.coroutines.delay

/**
 * 10-foot Search screen with an inline D-pad ergonomic 6x6 character grid + hardware keyboard
 * input on the left, and live debounced results grouped by media type on the right.
 */
@Composable
fun SearchScreen(
    session: KinoSession,
    repository: MediaRepository,
    onOpenItem: (BaseItemDto) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var groupedResults by remember { mutableStateOf<Map<String, List<BaseItemDto>>>(emptyMap()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            groupedResults = emptyMap()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(280L)
        groupedResults = runCatching { repository.search(session, query) }.getOrDefault(emptyMap())
        isSearching = false
    }

    val keyRows = remember {
        listOf(
            listOf("A", "B", "C", "D", "E", "F"),
            listOf("G", "H", "I", "J", "K", "L"),
            listOf("M", "N", "O", "P", "Q", "R"),
            listOf("S", "T", "U", "V", "W", "X"),
            listOf("Y", "Z", "0", "1", "2", "3"),
            listOf("4", "5", "6", "7", "8", "9")
        )
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(KinoPalette.Canvas)
            .padding(top = KinoMetrics.TopSafeMargin, start = KinoMetrics.HorizontalMargin, end = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(40.dp)
    ) {
        // Left 320dp D-pad Keyboard + Input
        Column(modifier = Modifier.width(316.dp).fillMaxHeight()) {
            Text(text = "RECHERCHE UNIVERSELLE", style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass))
            Spacer(Modifier.height(8.dp))
            KinoTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Film, série, artiste, genre...",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))

            // Quick utility row (Space / Backspace / Clear)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                KeyboardKey("ESPACE", Modifier.weight(1.3f)) { query += " " }
                KeyboardKey("EFF.", Modifier.weight(1f)) { if (query.isNotEmpty()) query = query.dropLast(1) }
                KeyboardKey("VIDER", Modifier.weight(1f)) { query = "" }
            }
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                keyRows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { ch ->
                            KeyboardKey(ch, Modifier.weight(1f)) { query += ch.lowercase() }
                        }
                    }
                }
            }
        }

        // Right: Live Grouped Media Results
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (query.isBlank()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "Saisis quelques lettres pour explorer toute ta médiathèque Jellyfin.",
                        style = KinoTheme.typography.bodyOverview
                    )
                }
            } else if (isSearching && groupedResults.isEmpty()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text(text = "Recherche de « $query »...", style = KinoTheme.typography.metaLine)
                }
            } else if (groupedResults.isEmpty()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "Aucun résultat pour « $query ».",
                        style = KinoTheme.typography.headlineSection
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(26.dp),
                    contentPadding = PaddingValues(bottom = 48.dp)
                ) {
                    groupedResults.forEach { (category, list) ->
                        item(key = "cat_$category") {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(text = category, style = KinoTheme.typography.headlineSection)
                                    Text(
                                        text = "${list.size}",
                                        style = KinoTheme.typography.techSpec.copy(color = KinoPalette.Brass)
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    items(list, key = { it.id }) { item ->
                                        when (item.type) {
                                            "MusicAlbum", "Audio" -> KinoSquareCard(
                                                item = item,
                                                imageUrl = repository.resolveImageUrl(session, item, "Primary", 360),
                                                onClick = { onOpenItem(item) },
                                                size = 152.dp
                                            )
                                            "Photo", "Episode" -> KinoWideCard(
                                                item = item,
                                                imageUrl = repository.resolveImageUrl(session, item, "Primary", 540),
                                                onClick = { onOpenItem(item) },
                                                width = 240.dp
                                            )
                                            else -> KinoPosterCard(
                                                item = item,
                                                imageUrl = repository.resolveImageUrl(session, item, "Primary", 360),
                                                onClick = { onOpenItem(item) },
                                                width = 140.dp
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
    }
}

@Composable
private fun KeyboardKey(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (focused) KinoPalette.FocusSurface else KinoPalette.Surface1)
            .border(1.dp, if (focused) KinoPalette.FocusSurface else KinoPalette.HairlineSubtle, RoundedCornerShape(6.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .focusable()
    ) {
        Text(
            text = label,
            style = KinoTheme.typography.techSpec.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (focused) KinoPalette.OnFocusSurface else KinoPalette.InkPrimary
            )
        )
    }
}
