package com.nuvio.app.features.watched

import com.nuvio.app.features.watchprogress.WatchProgressEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class WatchHistoryProjectionTest {
    @Test
    fun returnsNullWhenBothSourcesAreEmpty() {
        assertNull(buildWatchHistorySection(emptyList(), emptyList()))
    }

    @Test
    fun collapsesMultipleEpisodesOfSameSeriesWithLatestTimestamp() {
        val watched = listOf(
            WatchedItem(
                id = "tt0903747",
                type = "series",
                name = "Breaking Bad",
                season = 1,
                episode = 1,
                markedAtEpochMs = 1_000L,
            ),
            WatchedItem(
                id = "tt0903747",
                type = "show",
                name = "Breaking Bad",
                season = 1,
                episode = 2,
                markedAtEpochMs = 5_000L,
            ),
            WatchedItem(
                id = "tt0133093",
                type = "movie",
                name = "The Matrix",
                markedAtEpochMs = 3_000L,
            ),
        )
        val section = assertNotNull(buildWatchHistorySection(watched, emptyList()))
        assertEquals(2, section.items.size)
        assertEquals("tt0903747", section.items[0].id)
        assertEquals("series", section.items[0].type)
        assertEquals("tt0133093", section.items[1].id)
    }

    @Test
    fun fillsMissingArtworkFromWatchProgressEntry() {
        val progress = listOf(
            WatchProgressEntry(
                contentType = "movie",
                parentMetaId = "tt1375666",
                parentMetaType = "movie",
                videoId = "tt1375666",
                title = "Inception",
                poster = "https://img/poster.jpg",
                background = "https://img/bg.jpg",
                logo = "https://img/logo.png",
                lastPositionMs = 10_000L,
                durationMs = 100_000L,
                lastUpdatedEpochMs = 2_000L,
            ),
        )
        val watched = listOf(
            WatchedItem(
                id = "tt1375666",
                type = "movie",
                name = "Inception",
                poster = null,
                releaseInfo = "2010",
                markedAtEpochMs = 4_000L,
            ),
        )
        val section = assertNotNull(buildWatchHistorySection(watched, progress))
        assertEquals(1, section.items.size)
        val item = section.items.single()
        assertEquals("https://img/poster.jpg", item.poster)
        assertEquals("https://img/bg.jpg", item.banner)
        assertEquals("https://img/logo.png", item.logo)
        assertEquals("2010", item.releaseInfo)
    }

    @Test
    fun sortsMostRecentlyWatchedFirst() {
        val progress = listOf(
            WatchProgressEntry(
                contentType = "movie",
                parentMetaId = "m1",
                parentMetaType = "movie",
                videoId = "m1",
                title = "Old Movie",
                lastPositionMs = 1_000L,
                durationMs = 10_000L,
                lastUpdatedEpochMs = 100L,
            ),
            WatchProgressEntry(
                contentType = "series",
                parentMetaId = "s1",
                parentMetaType = "series",
                videoId = "s1:1:1",
                title = "Newest Show",
                lastPositionMs = 1_000L,
                durationMs = 10_000L,
                lastUpdatedEpochMs = 900L,
            ),
        )
        val watched = listOf(
            WatchedItem(
                id = "m2",
                type = "movie",
                name = "Middle Movie",
                markedAtEpochMs = 500L,
            ),
        )
        val section = assertNotNull(buildWatchHistorySection(watched, progress))
        assertEquals(listOf("s1", "m2", "m1"), section.items.map { it.id })
    }
}
