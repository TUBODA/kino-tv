package com.kino.tv.core.data

import com.kino.tv.core.domain.LibraryFilterState
import com.kino.tv.core.domain.SortField
import com.kino.tv.core.network.JellyfinApiClient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaRepositoryDemoAndLiveTvTest {

    private val repository = MediaRepository(
        apiClient = JellyfinApiClient("TestTV", "dev-test", "0.1.0")
    )
    private val demo = DemoMediaCatalog.DEMO_SESSION

    @Test
    fun `demo catalog exposes all 6 Jellyfin media libraries and rich home shelves`() = runTest {
        val feed = repository.loadHomeFeed(demo)
        val types = feed.libraries.mapNotNull { it.collectionType }.toSet()
        assertEquals(setOf("movies", "tvshows", "music", "photos", "books", "livetv"), types)
        assertTrue(feed.heroItems.isNotEmpty())
        assertTrue(feed.resumeItems.isNotEmpty())
        assertTrue(feed.nextUpItems.isNotEmpty())
        assertTrue(feed.latestByLibrary.size >= 5)
    }

    @Test
    fun `demo library sorting by letter and descending rating behaves deterministically`() = runTest {
        val letterD = repository.queryLibrary(
            session = demo,
            libraryId = "lib-movies",
            collectionType = "movies",
            filterState = LibraryFilterState(sortField = SortField.SORT_NAME, sortAscending = true, startsWithLetter = "D")
        )
        assertEquals(listOf("mov-dune2"), letterD.items.map { it.id })

        val topRated = repository.queryLibrary(
            session = demo,
            libraryId = "lib-movies",
            collectionType = "movies",
            filterState = LibraryFilterState(sortField = SortField.COMMUNITY_RATING, sortAscending = false)
        )
        val ratings = topRated.items.mapNotNull { it.communityRating }
        assertEquals(ratings.sortedDescending(), ratings)
    }

    @Test
    fun `demo detail bundles cover Series episodes Music tracks Lyrics and Live TV EPG`() = runTest {
        val series = repository.loadItemDetail(demo, "ser-severance")
        assertTrue(series.seasons.isNotEmpty())
        assertTrue(series.episodesBySeason.values.flatten().size >= 3)

        val album = repository.loadItemDetail(demo, "alb-ram")
        assertEquals(3, album.tracks.size)
        val lyrics = repository.getLyrics(demo, album.tracks.first().id)
        assertNotNull(lyrics)
        assertTrue(lyrics!!.lyrics.isNotEmpty())

        val liveTv = repository.loadLiveTvGuide(demo)
        assertTrue(liveTv.channels.size >= 4)
        assertTrue(liveTv.channels.all { ch -> liveTv.programsByChannel[ch.id].orEmpty().isNotEmpty() })

        val searchResults = repository.search(demo, "dune")
        assertTrue(searchResults.containsKey("Films"))
        assertTrue(searchResults.containsKey("Livres & BD"))

        val blade = repository.loadItemDetail(demo, "mov-blade").item
        val toggledFav = repository.toggleFavorite(demo, blade)
        assertFalse(toggledFav)
    }
}
