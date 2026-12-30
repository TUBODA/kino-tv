package com.kino.tv.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.kino.tv.core.data.DemoMediaCatalog
import com.kino.tv.core.designsystem.components.KinoPillButton
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.designsystem.theme.KinoTheme
import com.kino.tv.core.network.DiscoveredServer
import com.kino.tv.core.network.JellyfinApiClient
import com.kino.tv.core.network.KinoSession
import com.kino.tv.core.network.ResolvedServer
import com.kino.tv.core.network.UdpServerDiscovery
import com.kino.tv.core.network.model.PublicUserDto
import com.kino.tv.core.network.model.QuickConnectResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Calm, editorial 10-foot onboarding:
 * - Automatic LAN UDP 7359 discovery so zero IP typing is needed on local networks
 * - Quick Connect 6-digit TV code with automatic polling
 * - Public user tiles + password login + saved multi-server profiles
 * - Built-in offline Demo Mode to inspect the entire UI & sorting engine immediately
 */
@Composable
fun AuthScreen(
    apiClient: JellyfinApiClient,
    udpDiscovery: UdpServerDiscovery,
    savedSessions: List<KinoSession>,
    onAuthenticated: (KinoSession) -> Unit
) {
    val scope = rememberCoroutineScope()

    var discoveredServers by remember { mutableStateOf<List<DiscoveredServer>>(emptyList()) }
    var isScanningLan by remember { mutableStateOf(true) }
    var serverInput by remember { mutableStateOf("") }
    var resolvedServer by remember { mutableStateOf<ResolvedServer?>(null) }
    var publicUsers by remember { mutableStateOf<List<PublicUserDto>>(emptyList()) }
    var quickConnect by remember { mutableStateOf<QuickConnectResult?>(null) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerLanScan() {
        scope.launch {
            isScanningLan = true
            discoveredServers = emptyList()
            val found = mutableListOf<DiscoveredServer>()
            udpDiscovery.discover(timeoutMs = 2_400L).collect { srv ->
                if (found.none { it.resolvedAddress == srv.resolvedAddress }) {
                    found += srv
                    discoveredServers = found.toList()
                }
            }
            isScanningLan = false
        }
    }

    LaunchedEffect(Unit) {
        triggerLanScan()
    }

    // Automatic Quick Connect polling whenever a 6-digit code is active
    LaunchedEffect(resolvedServer?.baseUrl, quickConnect?.secret) {
        val srv = resolvedServer ?: return@LaunchedEffect
        val qc = quickConnect ?: return@LaunchedEffect
        if (qc.secret.isBlank()) return@LaunchedEffect
        while (isActive) {
            delay(3_000L)
            val status = runCatching { apiClient.pollQuickConnect(srv.baseUrl, qc.secret) }.getOrNull()
            if (status?.authenticated == true) {
                val auth = runCatching {
                    apiClient.authenticateWithQuickConnect(srv.baseUrl, qc.secret)
                }.getOrNull()
                if (auth != null && auth.accessToken.isNotBlank()) {
                    onAuthenticated(
                        KinoSession(
                            serverId = auth.serverId.ifBlank { srv.info.id },
                            serverName = srv.info.serverName,
                            serverUrl = srv.baseUrl,
                            userId = auth.user.id,
                            username = auth.user.name,
                            accessToken = auth.accessToken
                        )
                    )
                    return@LaunchedEffect
                }
            }
        }
    }

    fun connectToServer(rawAddress: String) {
        if (rawAddress.isBlank()) {
            errorMessage = "Saisis une adresse serveur (ex. 192.168.1.20 ou jellyfin.mondomaine.fr)."
            return
        }
        scope.launch {
            isBusy = true
            errorMessage = null
            runCatching {
                val resolved = apiClient.probeServer(rawAddress)
                val users = runCatching { apiClient.getPublicUsers(resolved.baseUrl) }.getOrDefault(emptyList())
                val qcEnabled = apiClient.isQuickConnectEnabled(resolved.baseUrl)
                val qc = if (qcEnabled) {
                    runCatching { apiClient.initiateQuickConnect(resolved.baseUrl) }.getOrNull()
                } else null
                Triple(resolved, users, qc)
            }.onSuccess { (resolved, users, qc) ->
                resolvedServer = resolved
                publicUsers = users
                quickConnect = qc
                if (users.size == 1) username = users.first().name
            }.onFailure { err ->
                errorMessage = err.message ?: "Impossible de contacter ce serveur Jellyfin."
            }
            isBusy = false
        }
    }

    fun signInWithPassword(user: String, pass: String) {
        val srv = resolvedServer ?: return
        if (user.isBlank()) {
            errorMessage = "Indique un nom d'utilisateur."
            return
        }
        scope.launch {
            isBusy = true
            errorMessage = null
            runCatching {
                apiClient.authenticateByName(srv.baseUrl, user.trim(), pass)
            }.onSuccess { auth ->
                onAuthenticated(
                    KinoSession(
                        serverId = auth.serverId.ifBlank { srv.info.id },
                        serverName = srv.info.serverName,
                        serverUrl = srv.baseUrl,
                        userId = auth.user.id,
                        username = auth.user.name,
                        accessToken = auth.accessToken
                    )
                )
            }.onFailure { err ->
                errorMessage = "Identifiants refusés (${err.message ?: "vérifie le mot de passe"})."
            }
            isBusy = false
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(KinoPalette.Canvas)
            .padding(horizontal = 56.dp, vertical = 42.dp),
        horizontalArrangement = Arrangement.spacedBy(52.dp)
    ) {
        // Left editorial column: Brand, Saved Sessions, LAN Auto-Discovery, Demo Mode
        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(28.dp)
                            .background(KinoPalette.Brass)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "KINO",
                        style = KinoTheme.typography.displayScreen.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 3.sp
                        )
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Client Android TV natif pour Jellyfin.\nRapide, sobre, pensé pour le salon.",
                    style = KinoTheme.typography.bodyOverview
                )

                Spacer(Modifier.height(28.dp))

                // Saved multi-server profiles
                if (savedSessions.isNotEmpty()) {
                    Text(text = "PROFILS RÉCENTS", style = KinoTheme.typography.eyebrow)
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        savedSessions.take(3).forEach { saved ->
                            SelectableServerRow(
                                title = "${saved.username} · ${saved.serverName}",
                                subtitle = saved.serverUrl,
                                onClick = { onAuthenticated(saved) }
                            )
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }

                // Automatic LAN Discovery
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isScanningLan) "RÉSEAU LOCAL · RECHERCHE..." else "SERVEURS DÉTECTÉS (LAN)",
                        style = KinoTheme.typography.eyebrow
                    )
                }
                Spacer(Modifier.height(10.dp))

                if (discoveredServers.isEmpty()) {
                    Text(
                        text = if (isScanningLan) {
                            "Écoute UDP sur le port 7359..."
                        } else {
                            "Aucun serveur Jellyfin détecté automatiquement sur ce réseau."
                        },
                        style = KinoTheme.typography.metaLine.copy(color = KinoPalette.InkMuted)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(discoveredServers, key = { it.resolvedAddress }) { srv ->
                            SelectableServerRow(
                                title = srv.name,
                                subtitle = srv.resolvedAddress,
                                onClick = {
                                    serverInput = srv.resolvedAddress
                                    connectToServer(srv.resolvedAddress)
                                }
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KinoPillButton(
                    label = "Explorer le mode démo",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { onAuthenticated(DemoMediaCatalog.DEMO_SESSION) }
                )
                KinoPillButton(
                    label = "Rescanner",
                    icon = Icons.Rounded.Refresh,
                    onClick = { triggerLanScan() }
                )
            }
        }

        // Subtle architectural hairline divider
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(KinoPalette.HairlineSubtle)
        )

        // Right column: Step 1 (Server Entry) or Step 2 (Quick Connect + Login)
        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            val activeServer = resolvedServer
            if (activeServer == null) {
                Text(text = "CONNEXION SERVEUR", style = KinoTheme.typography.eyebrow)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Adresse de ton serveur Jellyfin",
                    style = KinoTheme.typography.displayScreen
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Entre simplement l'IP locale (ex. 192.168.1.20) ou le nom de domaine : Kino détecte automatiquement HTTP/HTTPS et le port 8096.",
                    style = KinoTheme.typography.bodyOverview
                )
                Spacer(Modifier.height(24.dp))

                KinoTextField(
                    value = serverInput,
                    onValueChange = { serverInput = it },
                    placeholder = "192.168.1.20  ou  https://jellyfin.exemple.fr",
                    modifier = Modifier.fillMaxWidth()
                )

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = errorMessage!!,
                        style = KinoTheme.typography.metaLine.copy(color = KinoPalette.LiveRed)
                    )
                }

                Spacer(Modifier.height(22.dp))
                KinoPillButton(
                    label = if (isBusy) "Connexion en cours..." else "Continuer",
                    emphasized = true,
                    onClick = { if (!isBusy) connectToServer(serverInput) }
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KinoPillButton(
                        label = "Changer",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = {
                            resolvedServer = null
                            quickConnect = null
                            errorMessage = null
                        }
                    )
                    Column {
                        Text(text = activeServer.info.serverName, style = KinoTheme.typography.headlineSection)
                        Text(
                            text = "${activeServer.baseUrl}  ·  Jellyfin ${activeServer.info.version}",
                            style = KinoTheme.typography.techSpec.copy(color = KinoPalette.InkMuted)
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Quick Connect 6-digit TV block (zero typing!)
                val qc = quickConnect
                if (qc != null && qc.code.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(KinoPalette.Surface1)
                            .border(1.dp, KinoPalette.BrassBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 22.dp, vertical = 18.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "QUICK CONNECT",
                                style = KinoTheme.typography.eyebrow.copy(color = KinoPalette.Brass)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Saisis ce code dans Jellyfin sur ton téléphone ou navigateur",
                                style = KinoTheme.typography.metaLine
                            )
                        }
                        Spacer(Modifier.width(18.dp))
                        val spaced = qc.code.chunked(3).joinToString("  ")
                        Text(
                            text = spaced,
                            style = KinoTheme.typography.displayHero.copy(
                                fontSize = 34.sp,
                                letterSpacing = 4.sp,
                                color = KinoPalette.FocusSurface
                            )
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                }

                // Public users quick picker
                if (publicUsers.isNotEmpty()) {
                    Text(text = "PROFILS", style = KinoTheme.typography.eyebrow)
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(publicUsers, key = { it.id }) { user ->
                            KinoPillButton(
                                label = user.name,
                                icon = Icons.Rounded.Person,
                                emphasized = username == user.name,
                                onClick = {
                                    username = user.name
                                    if (!user.hasPassword) {
                                        signInWithPassword(user.name, "")
                                    }
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }

                Text(text = "IDENTIFIANTS", style = KinoTheme.typography.eyebrow)
                Spacer(Modifier.height(8.dp))
                KinoTextField(
                    value = username,
                    onValueChange = { username = it },
                    placeholder = "Nom d'utilisateur",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                KinoTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Mot de passe (laisser vide si aucun)",
                    isPassword = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = errorMessage!!,
                        style = KinoTheme.typography.metaLine.copy(color = KinoPalette.LiveRed)
                    )
                }

                Spacer(Modifier.height(18.dp))
                KinoPillButton(
                    label = if (isBusy) "Authentification..." else "Se connecter",
                    icon = Icons.Rounded.Key,
                    emphasized = true,
                    onClick = { if (!isBusy) signInWithPassword(username, password) }
                )
            }
        }
    }
}

@OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class)
@Composable
private fun SelectableServerRow(
    title: String,
    subtitle: String,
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
        borderColor = KinoPalette.Hairline,
        focusedBorderColor = KinoPalette.FocusSurface,
        borderWidth = 1.dp,
        focusedBorderWidth = 2.dp,
        focusedScale = 1.02f
    ) {
        val fg = androidx.tv.material3.LocalContentColor.current
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(fg.copy(alpha = 0.12f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = if (fg == KinoPalette.OnFocusSurface) fg else KinoPalette.Brass,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = KinoTheme.typography.titleCard.copy(color = fg),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = KinoTheme.typography.techSpec.copy(color = fg.copy(alpha = 0.72f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun KinoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(KinoPalette.Surface1)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) KinoPalette.FocusSurface else KinoPalette.Hairline,
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { focused = it.hasFocus }
            .padding(horizontal = 16.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = KinoTheme.typography.bodyOverview.copy(color = KinoPalette.InkMuted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = KinoTheme.typography.bodyOverview.copy(color = KinoPalette.InkPrimary),
            cursorBrush = SolidColor(KinoPalette.Brass),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { ev ->
                    if (ev.nativeKeyEvent.action != android.view.KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                    when (ev.nativeKeyEvent.keyCode) {
                        android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                            focusManager.moveFocus(FocusDirection.Down)
                            true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                            focusManager.moveFocus(FocusDirection.Up)
                            true
                        }
                        else -> false
                    }
                }
        )
    }
}
