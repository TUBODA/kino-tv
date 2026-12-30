package com.kino.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.kino.tv.core.data.HomeFeedData
import com.kino.tv.core.data.PlayerSettings
import com.kino.tv.core.designsystem.components.KinoCollapsibleNavRail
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
import kotlinx.coroutines.launch

/**
 * Type-safe navigation destinations inside Kino Android TV.
 * Full-screen immersive destinations (Player, Photo Lightbox, Book Reader, Music Now Playing)
 * cleanly hide the left navigation rail so cinema content commands 100% of the 16:9 viewport.
 */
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

    fun navigateTo(route: KinoRoute, replaceRoot: Boolean = false) {
        if (replaceRoot) {
            backStack.clear()
            backStack.add(route)
        } else {
            backStack.add(route)
        }
    }

    fun popBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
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

    BackHandler(enabled = backStack.size > 1) {
        popBack()
    }

    Row(modifier = Modifier.fillMaxSize().background(KinoPalette.Canvas)) {
        if (!currentRoute.isImmersiveFullScreen()) {
            KinoCollapsibleNavRail(
                libraries = homeFeed?.libraries.orEmpty(),
                activeDestinationId = currentRoute.railDestinationId(),
                username = session.username,
                nowPlayingTrackTitle = musicState.currentTrack?.name,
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
                onSelectSettings = { navigateTo(KinoRoute.Settings, replaceRoot = true) }
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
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
    }
}
