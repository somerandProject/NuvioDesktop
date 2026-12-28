package com.nuvio.app.features.streams

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class StreamLinkCacheRepositoryTest {

    @Test
    fun `movie cache key keeps legacy type and video id shape`() {
        val key = StreamLinkCacheRepository.contentKey(
            type = "movie",
            videoId = "tt123",
        )

        assertEquals("movie|tt123", key)
    }

    @Test
    fun `episode cache key is scoped to parent show and episode`() {
        val firstEpisode = StreamLinkCacheRepository.contentKey(
            type = "series",
            videoId = "video-id",
            parentMetaId = "tt999",
            season = 1,
            episode = 1,
        )
        val secondEpisode = StreamLinkCacheRepository.contentKey(
            type = "series",
            videoId = "video-id",
            parentMetaId = "tt999",
            season = 1,
            episode = 2,
        )

        assertNotEquals(firstEpisode, secondEpisode)
        assertEquals("series|tt999|s1|e1|video-id", firstEpisode)
    }

    @Test
    fun `rejects expired query timestamps and accepts future ones`() {
        val nowMs = 1_798_440_000_000L
        val pastSec = (nowMs / 1000L) - 120L
        val futureSec = (nowMs / 1000L) + 3600L

        assertTrue(StreamLinkCacheRepository.isLikelyExpiredUrl("https://cdn.example.com/v.mp4?exp=$pastSec", nowMs = nowMs))
        assertTrue(StreamLinkCacheRepository.isLikelyExpiredUrl("https://cdn.example.com/v.mp4?expires=${nowMs - 10_000L}", nowMs = nowMs))
        assertFalse(StreamLinkCacheRepository.isLikelyExpiredUrl("https://cdn.example.com/v.mp4?exp=$futureSec", nowMs = nowMs))
    }

    @Test
    fun `caps short lived google proxy hosts while keeping direct hosts valid`() {
        val nowMs = 1_798_440_000_000L
        val threeHoursAgo = nowMs - (3L * 60L * 60L * 1000L)
        val thirtyMinutesAgo = nowMs - (30L * 60L * 1000L)
        val tenDaysAgo = nowMs - (10L * 24L * 60L * 60L * 1000L)

        assertTrue(
            StreamLinkCacheRepository.isLikelyExpiredUrl(
                "https://video-downloads.googleusercontent.com/abc",
                nowMs = nowMs,
                cachedAtMs = threeHoursAgo,
            ),
        )
        assertFalse(
            StreamLinkCacheRepository.isLikelyExpiredUrl(
                "https://video-downloads.googleusercontent.com/abc",
                nowMs = nowMs,
                cachedAtMs = thirtyMinutesAgo,
            ),
        )
        assertFalse(
            StreamLinkCacheRepository.isLikelyExpiredUrl(
                "http://ftp16.circleftp.net/FILE/Show/ep1.mkv",
                nowMs = nowMs,
                cachedAtMs = tenDaysAgo,
            ),
        )
        assertFalse(
            StreamLinkCacheRepository.isLikelyExpiredUrl(
                "https://dl.ctgfun.com/disk6/ep1.mkv",
                nowMs = nowMs,
                cachedAtMs = tenDaysAgo,
            ),
        )
        assertFalse(
            StreamLinkCacheRepository.isLikelyExpiredUrl(
                "http://172.16.50.14/DHAKA-FLIX-14/movie.mkv",
                nowMs = nowMs,
                cachedAtMs = tenDaysAgo,
            ),
        )
    }
}
