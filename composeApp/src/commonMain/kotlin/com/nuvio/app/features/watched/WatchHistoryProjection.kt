package com.nuvio.app.features.watched

import com.nuvio.app.features.catalog.CatalogTarget
import com.nuvio.app.features.home.HomeCatalogSection
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.watchprogress.WatchProgressEntry

internal const val WATCH_HISTORY_SECTION_KEY = "nuvio_watch_history"

private data class WatchHistoryAccumulator(
    val id: String,
    val type: String,
    val name: String,
    val nameTimestampMs: Long,
    val latestTimestampMs: Long,
    val poster: String?,
    val banner: String?,
    val logo: String?,
    val releaseInfo: String?,
)

private fun normalizeHistoryType(rawType: String): String {
    val normalized = rawType.trim().lowercase()
    return when (normalized) {
        "show", "tv", "tvshow", "anime" -> "series"
        "film" -> "movie"
        else -> normalized.ifBlank { "movie" }
    }
}

private fun String?.takeNonBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

internal fun buildWatchHistorySection(
    watchedItems: List<WatchedItem>,
    watchProgressEntries: List<WatchProgressEntry>,
    title: String = "History",
): HomeCatalogSection? {
    val byKey = linkedMapOf<String, WatchHistoryAccumulator>()

    fun merge(
        rawId: String,
        rawType: String,
        rawName: String,
        timestampMs: Long,
        poster: String?,
        banner: String?,
        logo: String?,
        releaseInfo: String?,
    ) {
        val id = rawId.trim()
        val name = rawName.trim()
        if (id.isEmpty() || name.isEmpty()) return
        val type = normalizeHistoryType(rawType)
        val key = "$type:$id"
        val cleanPoster = poster.takeNonBlank()
        val cleanBanner = banner.takeNonBlank()
        val cleanLogo = logo.takeNonBlank()
        val cleanRelease = releaseInfo.takeNonBlank()
        val existing = byKey[key]
        if (existing == null) {
            byKey[key] = WatchHistoryAccumulator(
                id = id,
                type = type,
                name = name,
                nameTimestampMs = timestampMs,
                latestTimestampMs = timestampMs,
                poster = cleanPoster,
                banner = cleanBanner,
                logo = cleanLogo,
                releaseInfo = cleanRelease,
            )
        } else {
            val useCandidateName = timestampMs > existing.nameTimestampMs
            byKey[key] = WatchHistoryAccumulator(
                id = existing.id,
                type = existing.type,
                name = if (useCandidateName) name else existing.name,
                nameTimestampMs = if (useCandidateName) timestampMs else existing.nameTimestampMs,
                latestTimestampMs = maxOf(existing.latestTimestampMs, timestampMs),
                poster = if (timestampMs >= existing.latestTimestampMs) cleanPoster ?: existing.poster else existing.poster ?: cleanPoster,
                banner = if (timestampMs >= existing.latestTimestampMs) cleanBanner ?: existing.banner else existing.banner ?: cleanBanner,
                logo = if (timestampMs >= existing.latestTimestampMs) cleanLogo ?: existing.logo else existing.logo ?: cleanLogo,
                releaseInfo = if (timestampMs >= existing.latestTimestampMs) cleanRelease ?: existing.releaseInfo else existing.releaseInfo ?: cleanRelease,
            )
        }
    }

    for (entry in watchProgressEntries) {
        merge(
            rawId = entry.parentMetaId,
            rawType = entry.parentMetaType,
            rawName = entry.title,
            timestampMs = entry.lastUpdatedEpochMs,
            poster = entry.poster,
            banner = entry.background,
            logo = entry.logo,
            releaseInfo = null,
        )
    }

    for (item in watchedItems) {
        merge(
            rawId = item.id,
            rawType = item.type,
            rawName = item.name,
            timestampMs = item.normalizedMarkedAt().markedAtEpochMs,
            poster = item.poster,
            banner = null,
            logo = null,
            releaseInfo = item.releaseInfo,
        )
    }

    if (byKey.isEmpty()) return null

    val previews = byKey.values
        .sortedWith(
            compareByDescending<WatchHistoryAccumulator> { it.latestTimestampMs }
                .thenBy { it.name.lowercase() },
        )
        .map { acc ->
            MetaPreview(
                id = acc.id,
                type = acc.type,
                name = acc.name,
                poster = acc.poster,
                banner = acc.banner,
                logo = acc.logo,
                releaseInfo = acc.releaseInfo,
            )
        }

    return HomeCatalogSection(
        key = WATCH_HISTORY_SECTION_KEY,
        title = title,
        subtitle = "",
        addonName = "",
        target = CatalogTarget.Addon(
            manifestUrl = "",
            contentType = "movie",
            catalogId = WATCH_HISTORY_SECTION_KEY,
            supportsPagination = false,
        ),
        items = previews,
    )
}
