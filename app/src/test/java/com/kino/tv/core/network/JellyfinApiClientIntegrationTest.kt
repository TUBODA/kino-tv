package com.kino.tv.core.network

import com.kino.tv.core.domain.AndroidTvDeviceProfile
import com.kino.tv.core.domain.LibraryFilterState
import com.kino.tv.core.domain.MediaFilterEngine
import com.kino.tv.core.domain.PlayMethod
import com.kino.tv.core.domain.PlaybackUrlResolver
import com.kino.tv.core.domain.QualityFacet
import com.kino.tv.core.domain.SortField
import com.kino.tv.core.domain.WatchStatusFilter
import com.kino.tv.core.network.model.BaseItemDto
import com.kino.tv.core.network.model.UserItemDataDto
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class JellyfinApiClientIntegrationTest {

    private lateinit var server: MockWebServer
    private lateinit var client: JellyfinApiClient
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        baseUrl = server.url("").toString().trimEnd('/')
        client = JellyfinApiClient(
            deviceName = "Nvidia Shield \"Pro\"",
            deviceId = "shield-test-01",
            appVersion = "0.1.0"
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `quick connect flow and auth header round-trip against mock Jellyfin server`() = runTest {
        server.enqueue(MockResponse().setBody("true"))
        server.enqueue(
            MockResponse().setBody(
                """{"Authenticated":false,"Secret":"sec-999","Code":"482910"}"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """{"Authenticated":true,"Secret":"sec-999","Code":"482910"}"""
            )
        )
        server.enqueue(
            MockResponse().setBody(
                """{"User":{"Id":"u-1","Name":"Alex"},"AccessToken":"token-xyz","ServerId":"s-1"}"""
            )
        )

        assertTrue(client.isQuickConnectEnabled(baseUrl))
        val initiated = client.initiateQuickConnect(baseUrl)
        assertEquals("482910", initiated.code)
        val polled = client.pollQuickConnect(baseUrl, initiated.secret)
        assertTrue(polled.authenticated)
        val auth = client.authenticateWithQuickConnect(baseUrl, initiated.secret)
        assertEquals("token-xyz", auth.accessToken)
        assertEquals("Alex", auth.user.name)

        val req = server.takeRequest()
        assertTrue(req.getHeader("Authorization")!!.startsWith("MediaBrowser Client=\"Kino\""))
    }

    @Test
    fun `items query builds complete Jellyfin filter and sort parameters`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"Items":[{"Id":"m1","Name":"Dune","Type":"Movie","ProductionYear":2024}],"TotalRecordCount":1,"StartIndex":0}"""
            )
        )
        val session = KinoSession("s1", "Home", baseUrl, "u-42", "Alex", "tok-1")
        val state = LibraryFilterState(
            sortField = SortField.COMMUNITY_RATING,
            sortAscending = false,
            watchStatus = WatchStatusFilter.UNPLAYED,
            genres = setOf("Science-Fiction"),
            qualityFacets = setOf(QualityFacet.UHD_4K, QualityFacet.HAS_SUBTITLES),
            minRating = 7.5,
            startsWithLetter = "D"
        )
        val query = MediaFilterEngine.toItemsQuery("lib-1", "movies", state)
        val response = client.getItems(session, query)
        assertEquals(1, response.items.size)

        val recorded = server.takeRequest()
        val url = recorded.requestUrl!!
        assertEquals("/Users/u-42/Items", url.encodedPath)
        assertEquals("lib-1", url.queryParameter("ParentId"))
        assertEquals("Movie", url.queryParameter("IncludeItemTypes"))
        assertEquals("CommunityRating,SortName", url.queryParameter("SortBy"))
        assertEquals("Descending", url.queryParameter("SortOrder"))
        assertEquals("IsUnplayed", url.queryParameter("Filters"))
        assertEquals("Science-Fiction", url.queryParameter("Genres"))
        assertEquals("true", url.queryParameter("Is4K"))
        assertEquals("true", url.queryParameter("HasSubtitles"))
        assertEquals("7.5", url.queryParameter("MinCommunityRating"))
        assertEquals("D", url.queryParameter("NameStartsWith"))
    }

    @Test
    fun `playback negotiation falls back cleanly to absolute HLS TranscodingUrl when DirectPlay unsupported`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "PlaySessionId": "ps-77",
                  "MediaSources": [
                    {
                      "Id": "ms-1",
                      "Container": "mkv",
                      "Bitrate": 45000000,
                      "SupportsDirectPlay": false,
                      "SupportsDirectStream": false,
                      "SupportsTranscoding": true,
                      "TranscodingUrl": "/videos/item-9/master.m3u8?PlaySessionId=ps-77&api_key=tok-1",
                      "TranscodingSubProtocol": "hls",
                      "DefaultAudioStreamIndex": 1,
                      "DefaultSubtitleStreamIndex": 2,
                      "MediaStreams": [
                        {"Index": 0, "Type": "Video", "Codec": "hevc", "Width": 3840, "Height": 2160, "VideoRangeType": "DOVI"},
                        {"Index": 1, "Type": "Audio", "Codec": "truehd", "Language": "fre", "Channels": 8, "DisplayTitle": "TrueHD Atmos"},
                        {"Index": 2, "Type": "Subtitle", "Codec": "subrip", "Language": "fre", "IsExternal": true, "DeliveryUrl": "/Videos/item-9/ms-1/Subtitles/2/0/Stream.vtt"}
                      ]
                    }
                  ]
                }
                """.trimIndent()
            )
        )
        val session = KinoSession("s1", "Home", baseUrl, "u-42", "Alex", "tok-1")
        val item = BaseItemDto(
            id = "item-9",
            name = "Blade Runner 2049",
            type = "Movie",
            userData = UserItemDataDto(playbackPositionTicks = 120_000_000L) // 12 seconds
        )
        val info = client.getPlaybackInfo(session, item.id, AndroidTvDeviceProfile.build())
        val resolved = PlaybackUrlResolver.resolve(session, item, info, client)

        assertNotNull(resolved)
        assertEquals(PlayMethod.TRANSCODE, resolved!!.playMethod)
        assertTrue(resolved.isHls)
        assertEquals("$baseUrl/videos/item-9/master.m3u8?PlaySessionId=ps-77&api_key=tok-1", resolved.streamUrl)
        assertEquals(12_000L, resolved.startPositionMs)
        assertEquals(1, resolved.externalSubtitles.size)
        assertEquals("text/vtt", resolved.externalSubtitles.first().mimeType)
        assertEquals("$baseUrl/Videos/item-9/ms-1/Subtitles/2/0/Stream.vtt", resolved.externalSubtitles.first().url)
    }

    @Test
    fun `missing MediaSegments endpoint on Jellyfin 10-9 degrades gracefully to empty list`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("Not Found"))
        val session = KinoSession("s1", "Home", baseUrl, "u-42", "Alex", "tok-1")
        val segments = client.getMediaSegments(session, "ep-1")
        assertTrue(segments.isEmpty())
    }

    @Test
    fun `malformed optional fields in Jellyfin JSON still deserialize cleanly`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"Id":"x1","Name":"Minimal Item","Type":"Movie","UnknownFutureField":{"nested":123}}"""
            )
        )
        val session = KinoSession("s1", "Home", baseUrl, "u-42", "Alex", "tok-1")
        val detail = client.getItemDetail(session, "x1")
        assertEquals("Minimal Item", detail.name)
        assertFalse(detail.mediaSources.isNotEmpty())
    }
}
