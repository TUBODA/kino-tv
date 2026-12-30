package com.kino.tv.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.kino.tv.core.data.PlayerSettings
import com.kino.tv.core.designsystem.components.KinoPillButton
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.domain.SavedLibraryView
import com.kino.tv.core.network.KinoSession

/**
 * Clean 10-foot Settings screen: Server/Account info, Playback & Transcoding preferences,
 * Subtitle scaling, and management of pinned 2.0 Custom Library Views.
 */
@Composable
fun SettingsScreen(
    session: KinoSession,
    playerSettings: PlayerSettings,
    savedViews: List<SavedLibraryView>,
    onUpdateSettings: ((PlayerSettings) -> PlayerSettings) -> Unit,
    onDeleteSavedView: (String) -> Unit,
    onSwitchServerOrLogout: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = KinoMetrics.HorizontalMargin,
            vertical = KinoMetrics.TopSafeMargin
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)
    ) {
        item {
            Text(text = "RÉGLAGES KINO", style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass))
            Spacer(Modifier.height(4.dp))
            Text(text = "Serveur, Lecture & Vues Rapides", style = KinoTheme.typography.displayScreen)
            Spacer(Modifier.height(10.dp))
        }

        // Server & Account Card
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(KinoPalette.Surface1)
                    .border(1.dp, KinoPalette.Hairline, RoundedCornerShape(10.dp))
                    .padding(20.dp)
            ) {
                Column {
                    Text(text = "SERVEUR ACTIF", style = KinoTheme.typography.eyebrow)
                    Spacer(Modifier.height(4.dp))
                    Text(text = "${session.serverName}  ·  ${session.username}", style = KinoTheme.typography.headlineSection)
                    Text(text = session.serverUrl, style = KinoTheme.typography.techSpec.copy(color = KinoPalette.InkMuted))
                }
                KinoPillButton(
                    label = "Changer de serveur / compte",
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    onClick = onSwitchServerOrLogout
                )
            }
        }

        // Playback Settings
        item {
            Spacer(Modifier.height(8.dp))
            Text(text = "LECTEUR VIDÉO & QUALITÉ", style = KinoTheme.typography.eyebrow)
        }

        item {
            SettingToggleRow(
                title = "Privilégier le Direct Play matériel",
                subtitle = "Lit les flux 4K HEVC/AV1/Dolby Vision sans transcodage lorsque la TV le supporte.",
                valueLabel = if (playerSettings.preferDirectPlay) "Activé" else "Désactivé",
                onClick = { onUpdateSettings { it.copy(preferDirectPlay = !it.preferDirectPlay) } }
            )
        }

        item {
            val bitrateSteps = listOf(120, 60, 40, 20, 10)
            SettingToggleRow(
                title = "Débit vidéo maximal",
                subtitle = "Plafond envoyé à Jellyfin lors de la négociation PlaybackInfo.",
                valueLabel = if (playerSettings.maxBitrateMbps >= 120) "Illimité (120 Mbps)" else "${playerSettings.maxBitrateMbps} Mbps",
                onClick = {
                    onUpdateSettings { cur ->
                        val next = bitrateSteps[(bitrateSteps.indexOf(cur.maxBitrateMbps) + 1) % bitrateSteps.size]
                        cur.copy(maxBitrateMbps = next)
                    }
                }
            )
        }

        item {
            val scales = listOf(0.85f, 1.0f, 1.2f, 1.4f)
            SettingToggleRow(
                title = "Taille des sous-titres",
                subtitle = "Échelle d'affichage des sous-titres VTT/SRT sur l'écran TV.",
                valueLabel = "${(playerSettings.subtitleTextScale * 100).toInt()} %",
                onClick = {
                    onUpdateSettings { cur ->
                        val idx = scales.indexOfFirst { kotlin.math.abs(it - cur.subtitleTextScale) < 0.05f }
                        val next = scales[(idx + 1) % scales.size]
                        cur.copy(subtitleTextScale = next)
                    }
                }
            )
        }

        item {
            SettingToggleRow(
                title = "Passer automatiquement les génériques (MediaSegments)",
                subtitle = "Utilise les segments d'intro Jellyfin 10.10+ sans confirmation manuelle.",
                valueLabel = if (playerSettings.autoSkipIntro) "Automatique" else "Bouton à l'écran",
                onClick = { onUpdateSettings { it.copy(autoSkipIntro = !it.autoSkipIntro) } }
            )
        }

        item {
            SettingToggleRow(
                title = "Enchaîner l'épisode suivant",
                subtitle = "Affiche un compte à rebours discret pendant le générique de fin.",
                valueLabel = if (playerSettings.autoPlayNextEpisode) "Activé" else "Désactivé",
                onClick = { onUpdateSettings { it.copy(autoPlayNextEpisode = !it.autoPlayNextEpisode) } }
            )
        }

        item {
            SettingToggleRow(
                title = "Stats for Nerds par défaut",
                subtitle = "Affiche le HUD technique (méthode de lecture, codec, débit) au démarrage.",
                valueLabel = if (playerSettings.showTechHudByDefault) "Visible" else "Masqué",
                onClick = { onUpdateSettings { it.copy(showTechHudByDefault = !it.showTechHudByDefault) } }
            )
        }

        // Saved Custom Library Views
        if (savedViews.isNotEmpty()) {
            item {
                Spacer(Modifier.height(8.dp))
                Text(text = "VUES RAPIDES ÉPINGLÉES", style = KinoTheme.typography.eyebrow)
            }
            items(savedViews, key = { it.id }) { view ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(KinoPalette.Surface1)
                        .border(1.dp, KinoPalette.HairlineSubtle, RoundedCornerShape(8.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Column {
                        Text(text = view.label, style = KinoTheme.typography.titleCard)
                        Text(
                            text = "Tri : ${view.state.sortField.label}  ·  ${view.state.activeFilterCount} filtres",
                            style = KinoTheme.typography.metaLine
                        )
                    }
                    KinoPillButton(
                        label = "Supprimer",
                        icon = Icons.Rounded.DeleteOutline,
                        onClick = { onDeleteSavedView(view.id) }
                    )
                }
            }
        }
    }
}

@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    valueLabel: String,
    onClick: () -> Unit
) {
    com.kino.tv.core.designsystem.components.KinoTvSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        containerColor = KinoPalette.Surface1,
        focusedContainerColor = KinoPalette.FocusSurface,
        contentColor = KinoPalette.InkPrimary,
        focusedContentColor = KinoPalette.OnFocusSurface,
        borderColor = KinoPalette.HairlineSubtle,
        focusedBorderColor = KinoPalette.FocusSurface,
        borderWidth = 1.dp,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.015f
    ) {
        val fg = androidx.tv.material3.LocalContentColor.current
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 24.dp)) {
                Text(text = title, style = KinoTheme.typography.titleCard.copy(color = fg))
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = KinoTheme.typography.metaLine.copy(color = fg.copy(alpha = 0.72f))
                )
            }
            Text(
                text = valueLabel,
                style = KinoTheme.typography.techSpec.copy(
                    color = if (fg == KinoPalette.OnFocusSurface) fg else KinoPalette.Brass
                )
            )
        }
    }
}
