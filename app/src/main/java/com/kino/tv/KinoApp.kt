package com.kino.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import com.kino.tv.core.data.HomeFeedData
import com.kino.tv.core.data.PlayerSettings
import com.kino.tv.core.designsystem.components.KinoCollapsibleNavRail
import com.kino.tv.core.designsystem.theme.KinoMetrics
import com.kino.tv.core.designsystem.theme.KinoPalette
import com.kino.tv.core.domain.LibraryFilterState
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.feature.auth.AuthScreen
import com.kino.tv.feature.books.BookReaderScreen
import com.kino.tv.feature.detail.DetailScreen
import com.kino.tv.feature.home.HomeScreen
import com.kino.tv.feature.library.LibraryScreen
import com.kino.tv.feature.livetv.LiveTvScreen
import com.kino.tv.feature.music.MusicNowPlayingScreen
import com.kino.tv.feature.photos.PhotoLightboxScreen
import com.kino.tv.feature.player.CinemaPlayerScreen
import com.kino.tv.feature.search.SearchScreen
import com.kino.tv.feature.settings.SettingsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface KinoRoute {
    data object Home : KinoRoute
    data object Search : KinoRoute
    data object Settings : KinoRoute
    data class Library(
        val libraryId: String,
        val title: String,
        val collectionType: String?,
        val initialFilter: LibraryFilterState = LibraryFilterState()
    ) : KinoRoute

    data object LiveTv : KinoRoute
    data class Detail(val itemId: String) : KinoRoute
    data class VideoPlayer(
        val itemId: String,
        val audioIndex: Int? = null,
        val subtitleIndex: Int? = null
    ) : KinoRoute

    data object MusicNowPlaying : KinoRoute
    data class PhotoLightbox(val photos: List<BaseItemDto>, val initialIndex: Int) : KinoRoute
    data class BookReader(val item: BaseItemDto) : KinoRoute
}

private fun KinoRoute.isImmersiveFullScreen(): Boolean = when (this) {
    is KinoRoute.VideoPlayer,
    is KinoRoute.MusicNowPlaying,
    is KinoRoute.PhotoLightbox,
    is KinoRoute.BookReader -> true
    else -> false
}

private fun KinoRoute.railDestinationId(): String = when (this) {
    is KinoRoute.Home -> "home"
    is KinoRoute.Search -> "search"
    is KinoRoute.Settings -> "settings"
    is KinoRoute.Library -> libraryId
    is KinoRoute.LiveTv -> "lib-livetv"
    is KinoRoute.MusicNowPlaying -> "now_playing"
    else -> ""
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun KinoApp(app: KinoApplication) {
    val scope = rememberCoroutineScope()
    val activeSession by app.sessionStore.activeSession.collectAsState(initial = null)
    val savedSessions by app.sessionStore.savedSessions.collectAsState(initial = emptyList())
    val savedViews by app.sessionStore.savedViews.collectAsState(initial = emptyList())
    val playerSettings by app.sessionStore.playerSettings.collectAsState(initial = PlayerSettings())
    val musicState by app.musicController.state.collectAsState()

    val session = activeSession
    if (session == null) {
        AuthScreen(
            apiClient = app.apiClient,
            udpDiscovery = app.udpDiscovery,
            savedSessions = savedSessions,
            onAuthenticated = { newSession ->
                scope.launch { app.sessionStore.saveAndActivateSession(newSession) }
            }
        )
        return
    }

    val backStack = remember(session.serverUrl, session.userId) {
        mutableStateListOf<KinoRoute>(KinoRoute.Home)
    }
    val currentRoute = backStack.lastOrNull() ?: KinoRoute.Home

    var homeFeed by remember(session.serverUrl, session.userId) { mutableStateOf<HomeFeedData?>(null) }
    var homeLoading by remember(session.serverUrl, session.userId) { mutableStateOf(true) }
    var homeError by remember(session.serverUrl, session.userId) { mutableStateOf<String?>(null) }
    var railHasFocus by remember { mutableStateOf(false) }

    val railFocusRequester = remember { FocusRequester() }
    val contentFocusRequester = remember { FocusRequester() }

    fun reloadHome() {
        scope.launch {
            homeLoading = true
            homeError = null
            runCatching { app.mediaRepository.loadHomeFeed(session) }
                .onSuccess { homeFeed = it }
                .onFailure { homeError = it.message }
            homeLoading = false
        }
    }

    LaunchedEffect(session.serverUrl, session.userId) {
        reloadHome()
    }

    fun requestContentFocus() {
        scope.launch {
            delay(50L)
            runCatching { contentFocusRequester.requestFocus() }
        }
    }

    fun navigateTo(route: KinoRoute, replaceRoot: Boolean = false) {
        if (replaceRoot) {
            backStack.clear()
            backStack.add(route)
        } else {
            backStack.add(route)
        }
        requestContentFocus()
    }

    fun popBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
            requestContentFocus()
        }
    }

    fun openMediaItem(item: BaseItemDto) {
        when (item.type) {
            "Photo" -> navigateTo(KinoRoute.PhotoLightbox(listOf(item), 0))
            "Book" -> navigateTo(KinoRoute.BookReader(item))
            "TvChannel" -> navigateTo(KinoRoute.VideoPlayer(item.id))
            "Audio" -> {
                app.musicController.playQueue(session, listOf(item), 0)
                navigateTo(KinoRoute.MusicNowPlaying)
            }
            "Episode" -> navigateTo(KinoRoute.VideoPlayer(item.id))
            else -> navigateTo(KinoRoute.Detail(item.id))
        }
    }

    // Standard Android TV Back behavior:
    // 1. Sub-route (Detail, Player, etc.) -> pop back to previous screen
    // 2. Top-level screen while content is focused -> jump straight to Left Rail (no mashing LEFT 15x!)
    // 3. Top-level screen while already inside Left Rail (not Home) -> return to Home
    // 4. Home while inside Left Rail -> let system exit app
    val shouldInterceptBack = backStack.size > 1 ||
        (!currentRoute.isImmersiveFullScreen() && (!railHasFocus || currentRoute !is KinoRoute.Home))

    BackHandler(enabled = shouldInterceptBack) {
        when {
            backStack.size > 1 -> popBack()
            !railHasFocus -> runCatching { railFocusRequester.requestFocus() }
            currentRoute !is KinoRoute.Home -> navigateTo(KinoRoute.Home, replaceRoot = true)
        }
    }

    val showRail = !currentRoute.isImmersiveFullScreen()

    // Overlay Box layout: expanding the rail NEVER resizes or re-measures the content pane!
    Box(modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = if (showRail) KinoMetrics.RailCollapsedWidth else androidx.compose.ui.unit.Dp(0f))
                .focusRequester(contentFocusRequester)
                .focusRestorer()
                .focusGroup()
        ) {
            when (val route = currentRoute) {
                is KinoRoute.Home -> HomeScreen(
                    session = session,
                    repository = app.mediaRepository,
                    feed = homeFeed,
                    isLoading = homeLoading,
                    error = homeError,
                    onRetry = ::reloadHome,
                    onOpenItem = ::openMediaItem,
                    onPlayItem = { item ->
                        if (item.type == "Series") {
                            navigateTo(KinoRoute.Detail(item.id))
                        } else {
                            navigateTo(KinoRoute.VideoPlayer(item.id))
                        }
                    },
                    onOpenLibraryWithPreset = { libId, ct, title, state ->
                        navigateTo(KinoRoute.Library(libId, title, ct, state))
                    }
                )

                is KinoRoute.Search -> SearchScreen(
                    session = session,
                    repository = app.mediaRepository,
                    onOpenItem = ::openMediaItem
                )

                is KinoRoute.Library -> LibraryScreen(
                    session = session,
                    repository = app.mediaRepository,
                    libraryId = route.libraryId,
                    libraryTitle = route.title,
                    collectionType = route.collectionType,
                    initialFilterState = route.initialFilter,
                    savedViews = savedViews,
                    onSaveCustomView = { view -> scope.launch { app.sessionStore.saveLibraryView(view) } },
                    onOpenPhotoList = { photos, index -> navigateTo(KinoRoute.PhotoLightbox(photos, index)) },
                    onOpenItem = ::openMediaItem
                )

                is KinoRoute.LiveTv -> LiveTvScreen(
                    session = session,
                    repository = app.mediaRepository,
                    onTuneChannel = { ch -> navigateTo(KinoRoute.VideoPlayer(ch.id)) },
                    onPlayRecording = { rec -> navigateTo(KinoRoute.VideoPlayer(rec.id)) }
                )

                is KinoRoute.Detail -> DetailScreen(
                    session = session,
                    repository = app.mediaRepository,
                    itemId = route.itemId,
                    onOpenItem = ::openMediaItem,
                    onPlayVideo = { item, audioIdx, subIdx ->
                        navigateTo(KinoRoute.VideoPlayer(item.id, audioIdx, subIdx))
                    },
                    onPlayMusicQueue = { tracks, startIdx ->
                        app.musicController.playQueue(session, tracks, startIdx)
                        navigateTo(KinoRoute.MusicNowPlaying)
                    },
                    onOpenPhoto = { photo -> navigateTo(KinoRoute.PhotoLightbox(listOf(photo), 0)) },
                    onOpenBook = { book -> navigateTo(KinoRoute.BookReader(book)) }
                )

                is KinoRoute.VideoPlayer -> CinemaPlayerScreen(
                    session = session,
                    repository = app.mediaRepository,
                    playerSettings = playerSettings,
                    itemId = route.itemId,
                    initialAudioIndex = route.audioIndex,
                    initialSubtitleIndex = route.subtitleIndex,
                    onBack = {
                        popBack()
                        reloadHome()
                    }
                )

                is KinoRoute.MusicNowPlaying -> MusicNowPlayingScreen(
                    session = session,
                    repository = app.mediaRepository,
                    controller = app.musicController,
                    onBack = ::popBack
                )

                is KinoRoute.PhotoLightbox -> PhotoLightboxScreen(
                    session = session,
                    repository = app.mediaRepository,
                    photos = route.photos,
                    initialIndex = route.initialIndex,
                    onBack = ::popBack
                )

                is KinoRoute.BookReader -> BookReaderScreen(
                    session = session,
                    repository = app.mediaRepository,
                    item = route.item,
                    onBack = ::popBack
                )

                is KinoRoute.Settings -> SettingsScreen(
                    session = session,
                    playerSettings = playerSettings,
                    savedViews = savedViews,
                    onUpdateSettings = { transform ->
                        scope.launch { app.sessionStore.updatePlayerSettings(transform) }
                    },
                    onDeleteSavedView = { id ->
                        scope.launch { app.sessionStore.deleteLibraryView(id) }
                    },
                    onSwitchServerOrLogout = {
                        scope.launch { app.sessionStore.clearActiveSession() }
                    }
                )
            }
        }

        // Subtle scrim behind expanded rail overlay
        if (showRail && railHasFocus) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .background(Color.Black.copy(alpha = 0.52f))
            )
        }

        if (showRail) {
            KinoCollapsibleNavRail(
                libraries = homeFeed?.libraries.orEmpty(),
                activeDestinationId = currentRoute.railDestinationId(),
                username = session.username,
                nowPlayingTrackTitle = musicState.currentTrack?.name,
                expanded = railHasFocus,
                onRailFocusChanged = { railHasFocus = it },
                railFocusRequester = railFocusRequester,
                contentFocusRequester = contentFocusRequester,
                onSelectSearch = { navigateTo(KinoRoute.Search, replaceRoot = true) },
                onSelectHome = { navigateTo(KinoRoute.Home, replaceRoot = true) },
                onSelectLibrary = { lib ->
                    if (lib.collectionType.equals("livetv", ignoreCase = true)) {
                        navigateTo(KinoRoute.LiveTv, replaceRoot = true)
                    } else {
                        navigateTo(
                            KinoRoute.Library(
                                libraryId = lib.id,
                                title = lib.name,
                                collectionType = lib.collectionType
                            ),
                            replaceRoot = true
                        )
                    }
                },
                onSelectNowPlaying = { navigateTo(KinoRoute.MusicNowPlaying) },
                onSelectSettings = { navigateTo(KinoRoute.Settings, replaceRoot = true) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .zIndex(2f)
            )
        }
    }
}
