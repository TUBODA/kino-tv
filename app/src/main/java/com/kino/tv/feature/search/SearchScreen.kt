package com.kino.tv.feature.search

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import com.kino.tv.core.data.MediaRepository
import com.kino.tv.core.designsystem.components.KinoPosterCard
import com.kino.tv.core.designsystem.components.KinoSquareCard
import com.kino.tv.core.designsystem.components.KinoTvSurface
import com.kino.tv.core.designsystem.components.KinoWideCard
import com.kino.tv.core.designsystem.components.ProvideHorizontalRowAnchor
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.model.BaseItemDto
import kotlinx.coroutines.delay

/**
 * 10-foot Search screen with zero BasicTextField D-pad focus traps:
 * - Instant single-focus-target 6x6 TV keyboard on the left (auto-focused on 'A')
 * - Hardware/Bluetooth keyboard typing also supported via key preview listener
 * - Live debounced results grouped by media type on the right with focusRestorer
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SearchScreen(
    session: KinoSession,
    repository: MediaRepository,
    onOpenItem: (BaseItemDto) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var groupedResults by remember { mutableStateOf<Map<String, List<BaseItemDto>>>(emptyMap()) }
    var isSearching by remember { mutableStateOf(false) }
    val firstKeyFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(40L)
        runCatching { firstKeyFocus.requestFocus() }
    }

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
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = ev.nativeKeyEvent.keyCode
                when {
                    code == KeyEvent.KEYCODE_DEL -> {
                        if (query.isNotEmpty()) query = query.dropLast(1)
                        true
                    }
                    ev.nativeKeyEvent.unicodeChar in 32..126 -> {
                        query += ev.nativeKeyEvent.unicodeChar.toChar()
                        true
                    }
                    else -> false
                }
            }
            .padding(top = KinoMetrics.TopSafeMargin, start = KinoMetrics.HorizontalMargin, end = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(40.dp)
    ) {
        // Left 316dp D-pad Keyboard (zero popup keyboard lag!)
        Column(
            modifier = Modifier
                .width(316.dp)
                .fillMaxHeight()
                .focusRestorer()
                .focusGroup()
        ) {
            Text(text = "RECHERCHE UNIVERSELLE", style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass))
            Spacer(Modifier.height(8.dp))

            // Clean non-trapping query readout bar
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(KinoPalette.Surface1)
                    .border(1.dp, KinoPalette.Hairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = if (query.isEmpty()) "Film, série, artiste, genre..." else "$query▏",
                    style = KinoTheme.typography.bodyOverview.copy(
                        color = if (query.isEmpty()) KinoPalette.InkMuted else KinoPalette.InkPrimary
                    ),
                    maxLines = 1
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                KeyboardKey("ESPACE", Modifier.weight(1.3f)) { query += " " }
                KeyboardKey("EFF.", Modifier.weight(1f)) { if (query.isNotEmpty()) query = query.dropLast(1) }
                KeyboardKey("VIDER", Modifier.weight(1f)) { query = "" }
            }
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                keyRows.forEachIndexed { rIdx, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEachIndexed { cIdx, ch ->
                            val mod = if (rIdx == 0 && cIdx == 0) {
                                Modifier.weight(1f).focusRequester(firstKeyFocus)
                            } else {
                                Modifier.weight(1f)
                            }
                            KeyboardKey(ch, mod) { query += ch.lowercase() }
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
                    Text(text = "Aucun résultat pour « $query ».", style = KinoTheme.typography.headlineSection)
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
                                ProvideHorizontalRowAnchor(0.05f) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        modifier = Modifier.focusRestorer().focusGroup()
                                    ) {
                                        items(list, key = { it.id }) { item ->
                                            when (item.type) {
                                                "MusicAlbum", "Audio" -> {
                                                    val url = remember(item.id) { repository.resolveImageUrl(session, item, "Primary", 320) }
                                                    KinoSquareCard(item, url, { onOpenItem(item) }, size = 150.dp)
                                                }
                                                "Photo", "Episode" -> {
                                                    val url = remember(item.id) { repository.resolveImageUrl(session, item, "Primary", 480) }
                                                    KinoWideCard(item, url, { onOpenItem(item) }, width = 236.dp)
                                                }
                                                else -> {
                                                    val url = remember(item.id) { repository.resolveImageUrl(session, item, "Primary", 300) }
                                                    KinoPosterCard(item, url, { onOpenItem(item) }, width = 138.dp)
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
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun KeyboardKey(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    KinoTvSurface(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(6.dp),
        containerColor = KinoPalette.Surface1,
        focusedContainerColor = KinoPalette.FocusSurface,
        contentColor = KinoPalette.InkPrimary,
        focusedContentColor = KinoPalette.OnFocusSurface,
        borderColor = KinoPalette.HairlineSubtle,
        focusedBorderColor = KinoPalette.FocusSurface,
        borderWidth = 1.dp,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.04f
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = KinoTheme.typography.techSpec.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LocalContentColor.current
                )
            )
        }
    }
}
