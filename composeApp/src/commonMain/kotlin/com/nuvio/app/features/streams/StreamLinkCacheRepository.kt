package com.nuvio.app.features.streams

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CachedStreamLink(
    val url: String = "",
    val streamName: String,
    val addonName: String,
    val addonId: String,
    val cachedAtMs: Long,
    val requestHeaders: Map<String, String> = emptyMap(),
    val responseHeaders: Map<String, String> = emptyMap(),
    val filename: String? = null,
    val videoHash: String? = null,
    val videoSize: Long? = null,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val sources: List<String> = emptyList(),
    val bingeGroup: String? = null,
    val streamType: String? = null,
    val contentLanguage: String? = null,
    val addonLogo: String? = null,
    val streamDescription: String? = null,
    val clearKeys: String? = null,
    /** A built-in Usenet release's NZB, kept without its indexer's API key; [url] is then blank. */
    val nzbUrl: String? = null,
    /** The kept release's name, which its binge group and outcome are found by. */
    val releaseTitle: String? = null,
    val publishedAt: Long? = null,
    /** The season and episode the kept release was searched by, when the episode's own numbering differs. */
    val usenetSeason: Int? = null,
    val usenetEpisode: Int? = null,
)

internal expect fun epochMs(): Long

object StreamLinkCacheRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private const val EXPIRY_SAFETY_MARGIN_MS = 60_000L
    private const val SHORT_LIVED_HOST_MAX_AGE_MS = 2L * 60L * 60L * 1_000L
    private val expiryQueryParams = setOf("exp", "expires", "e", "validto", "token_expires")
    private val shortLivedHostSuffixes = listOf("googleusercontent.com", "googlevideo.com")

    /**
     * Detects cached direct URLs that are already expired or past the safe TTL
     * for short-lived signed proxy hosts so Continue Watching falls back to
     * picking a fresh source instead of failing playback with HTTP 400/403.
     */
    internal fun isLikelyExpiredUrl(
        url: String,
        nowMs: Long = epochMs(),
        cachedAtMs: Long = 0L,
    ): Boolean {
        if (url.isBlank()) return false
        val withoutFragment = url.substringBefore('#')
        val host = withoutFragment
            .substringAfter("://", "")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore(':')
            .lowercase()
        if (host.isNotEmpty() && shortLivedHostSuffixes.any { suffix -> host == suffix || host.endsWith(".$suffix") }) {
            if (cachedAtMs > 0L && nowMs - cachedAtMs > SHORT_LIVED_HOST_MAX_AGE_MS) {
                return true
            }
        }
        val query = withoutFragment.substringAfter('?', "")
        if (query.isEmpty()) return false
        for (pair in query.split('&')) {
            val key = pair.substringBefore('=').lowercase()
            if (key !in expiryQueryParams) continue
            val rawValue = pair.substringAfter('=', "").trim()
            val numeric = rawValue.toLongOrNull() ?: continue
            // Values >= 10^12 are already milliseconds; smaller values >= 10^9 are Unix seconds.
            val expiryMs = when {
                numeric >= 1_000_000_000_000L -> numeric
                numeric >= 1_000_000_000L -> numeric * 1_000L
                else -> continue
            }
            if (nowMs + EXPIRY_SAFETY_MARGIN_MS >= expiryMs) {
                return true
            }
        }
        return false
    }

    fun contentKey(
        type: String,
        videoId: String,
        parentMetaId: String? = null,
        season: Int? = null,
        episode: Int? = null,
    ): String {
        val normalizedType = type.lowercase()
        return if (!parentMetaId.isNullOrBlank() && season != null && episode != null) {
            "$normalizedType|${parentMetaId.trim()}|s$season|e$episode|$videoId"
        } else {
            "$normalizedType|$videoId"
        }
    }

    fun save(
        contentKey: String,
        url: String,
        streamName: String,
        addonName: String,
        addonId: String,
        requestHeaders: Map<String, String> = emptyMap(),
        responseHeaders: Map<String, String> = emptyMap(),
        filename: String? = null,
        videoHash: String? = null,
        videoSize: Long? = null,
        infoHash: String? = null,
        fileIdx: Int? = null,
        sources: List<String> = emptyList(),
        bingeGroup: String? = null,
        streamType: String? = null,
        contentLanguage: String? = null,
        addonLogo: String? = null,
        streamDescription: String? = null,
        clearKeys: String? = null,
        nzbUrl: String? = null,
        releaseTitle: String? = null,
        publishedAt: Long? = null,
        usenetSeason: Int? = null,
        usenetEpisode: Int? = null,
    ) {
        val entry = CachedStreamLink(
            url = url,
            streamName = streamName,
            addonName = addonName,
            addonId = addonId,
            cachedAtMs = epochMs(),
            requestHeaders = requestHeaders,
            responseHeaders = responseHeaders,
            filename = filename,
            videoHash = videoHash,
            videoSize = videoSize,
            infoHash = infoHash,
            fileIdx = fileIdx,
            sources = sources,
            bingeGroup = bingeGroup,
            streamType = streamType,
            contentLanguage = contentLanguage,
            addonLogo = addonLogo,
            streamDescription = streamDescription,
            clearKeys = clearKeys,
            nzbUrl = nzbUrl,
            releaseTitle = releaseTitle,
            publishedAt = publishedAt,
            usenetSeason = usenetSeason,
            usenetEpisode = usenetEpisode,
        )
        val payload = json.encodeToString(CachedStreamLink.serializer(), entry)
        StreamLinkCacheStorage.saveEntry(hashedKey(contentKey), payload)
    }

    fun remove(contentKey: String) {
        StreamLinkCacheStorage.removeEntry(hashedKey(contentKey))
    }

    fun getValid(contentKey: String, maxAgeMs: Long): CachedStreamLink? {
        if (maxAgeMs <= 0L) return null
        val raw = StreamLinkCacheStorage.loadEntry(hashedKey(contentKey)) ?: return null
        val entry = runCatching {
            json.decodeFromString(CachedStreamLink.serializer(), raw)
        }.getOrNull() ?: run {
            StreamLinkCacheStorage.removeEntry(hashedKey(contentKey))
            return null
        }
        val now = epochMs()
        val age = now - entry.cachedAtMs
        if (entry.cachedAtMs <= 0L || age > maxAgeMs) {
            StreamLinkCacheStorage.removeEntry(hashedKey(contentKey))
            return null
        }
        if (entry.url.isNotBlank() && isLikelyExpiredUrl(entry.url, nowMs = now, cachedAtMs = entry.cachedAtMs)) {
            StreamLinkCacheStorage.removeEntry(hashedKey(contentKey))
            return null
        }
        if (entry.url.isBlank() && entry.infoHash.isNullOrBlank() && entry.nzbUrl.isNullOrBlank()) {
            StreamLinkCacheStorage.removeEntry(hashedKey(contentKey))
            return null
        }
        return entry
    }

    /**
     * Patches only the videoHash (and optionally videoSize) on an existing cache
     * entry without touching any other fields or resetting cachedAtMs.
     * Does nothing when no entry exists for [contentKey].
     */
    fun updateVideoHash(contentKey: String, videoHash: String?, videoSize: Long?) {
        val hashed = hashedKey(contentKey)
        val raw = StreamLinkCacheStorage.loadEntry(hashed) ?: return
        val existing = runCatching {
            json.decodeFromString(CachedStreamLink.serializer(), raw)
        }.getOrNull() ?: return
        val updated = existing.copy(
            videoHash = videoHash ?: existing.videoHash,
            videoSize = videoSize ?: existing.videoSize,
        )
        val payload = json.encodeToString(CachedStreamLink.serializer(), updated)
        StreamLinkCacheStorage.saveEntry(hashed, payload)
    }

    private fun hashedKey(contentKey: String): String {
        val hash = contentKey.fold(0L) { acc, c -> acc * 31 + c.code }.toULong()
        return "stream_link_$hash"
    }
}
