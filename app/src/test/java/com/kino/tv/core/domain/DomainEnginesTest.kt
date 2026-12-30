package com.kino.tv.core.domain

import com.kino.tv.core.data.DemoMediaCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainEnginesTest {

    @Test
    fun `combined server and client facets filter accurately without duplicates`() {
        val catalog = DemoMediaCatalog()
        val state = LibraryFilterState(
            sortField = SortField.COMMUNITY_RATING,
            sortAscending = false,
            watchStatus = WatchStatusFilter.UNPLAYED,
            qualityFacets = setOf(QualityFacet.UHD_4K, QualityFacet.HDR_DOVI),
            audioLanguages = setOf("fr"),
            durationBucket = DurationBucket.SHORT_UNDER_90M
        )
        val result = catalog.queryLibrary("lib-movies", "movies", state)
        // Cours, Lola, cours is 81min, unplayed, 4K AV1 HDR10, audio DE/FR
        assertEquals(listOf("mov-runlola"), result.items.map { it.id })
        assertEquals(5, state.activeFilterCount)
    }

    @Test
    fun `applyClientRefinement deduplicates identical item ids and handles language aliases`() {
        val catalog = DemoMediaCatalog()
        val all = catalog.queryLibrary("lib-movies", "movies", LibraryFilterState()).items
        val duplicated = all + all.first()
        val filtered = MediaFilterEngine.applyClientRefinement(
            duplicated,
            LibraryFilterState(audioLanguages = setOf("french"), qualityFacets = setOf(QualityFacet.DOLBY_VISION_ONLY))
        )
        val ids = filtered.map { it.id }
        assertEquals(ids.distinct(), ids)
        assertTrue("mov-blade" in ids)
        assertTrue("mov-dune2" in ids)
    }

    @Test
    fun `extractTechSpecs surfaces crisp 4K DV HEVC ATMOS language specs`() {
        val catalog = DemoMediaCatalog()
        val blade = catalog.detailFor("mov-blade").item
        val labels = MediaFilterEngine.extractTechSpecs(blade).map { it.label }
        assertTrue("4K" in labels)
        assertTrue("DV" in labels)
        assertTrue("HEVC" in labels)
        assertTrue("ATMOS" in labels)
        assertTrue("EN/FR" in labels)
    }

    @Test
    fun `ticks converter round-trips and formats French durations accurately`() {
        assertEquals(12_000L, TicksConverter.ticksToMs(120_000_000L))
        assertEquals(120_000_000L, TicksConverter.msToTicks(12_000L))
        assertEquals("2h 44m", TicksConverter.formatDuration(TicksConverter.msToTicks(164L * 60_000L)))
        assertEquals("48 min", TicksConverter.formatDuration(TicksConverter.msToTicks(48L * 60_000L)))
        assertEquals("1h 26m rest.", TicksConverter.formatRemaining(
            TicksConverter.msToTicks(164L * 60_000L),
            TicksConverter.msToTicks(78L * 60_000L)
        ))
        assertEquals("1:05:09", TicksConverter.formatClockMs(3_909_000L))
    }

    @Test
    fun `blurhash decoder extracts DC ambient color and handles malformed hashes safely`() {
        val valid = "L45N9T0f00-V00NH~BIV00%2^*Rj"
        val ambient = BlurHashDecoder.extractAmbientColorArgb(valid)
        assertTrue(ambient != BlurHashDecoder.FALLBACK_AMBIENT_ARGB)
        assertEquals(0xFF, (ambient ushr 24) and 0xFF)

        val pixels = BlurHashDecoder.decodePixelsArgb(valid, width = 8, height = 6)
        assertNotNull(pixels)
        assertEquals(48, pixels!!.size)

        // Malformed / short / null hashes must never throw
        assertEquals(BlurHashDecoder.FALLBACK_AMBIENT_ARGB, BlurHashDecoder.extractAmbientColorArgb(null))
        assertEquals(BlurHashDecoder.FALLBACK_AMBIENT_ARGB, BlurHashDecoder.extractAmbientColorArgb("abc"))
        assertEquals(BlurHashDecoder.FALLBACK_AMBIENT_ARGB, BlurHashDecoder.extractAmbientColorArgb("zzzzzzzzzz"))
        assertNull(BlurHashDecoder.decodePixelsArgb("corrupted!hash"))
    }
}
