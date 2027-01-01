package com.nuvio.app.features.watched

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.ui.NuvioScreenHeader
import com.nuvio.app.core.ui.ScreenActivityEffect
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioSafeBottomPadding
import com.nuvio.app.core.ui.posterGridColumnCountForViewport
import com.nuvio.app.core.ui.rememberPosterCardStyleUiState
import com.nuvio.app.core.ui.withDuplicateSafeLazyKeys
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.home.components.HomePosterCard
import com.nuvio.app.features.home.components.homeSectionHorizontalPaddingForWidth
import com.nuvio.app.features.home.stableKey
import com.nuvio.app.features.watching.application.WatchingState
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.isDesktop
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

private enum class WatchHistoryFilter(val label: String) {
    All("All"),
    Movies("Movies"),
    Series("Series"),
}

@Composable
fun HistoryScreen(
    modifier: Modifier = Modifier,
    topChromePadding: Dp = 0.dp,
    scrollToTopRequests: Flow<Unit> = emptyFlow(),
    onPosterClick: ((MetaPreview) -> Unit)? = null,
    onPosterLongClick: ((MetaPreview) -> Unit)? = null,
) {
    val gridState = rememberLazyGridState()
    val posterCardStyle = rememberPosterCardStyleUiState()
    var selectedFilter by rememberSaveable { mutableStateOf(WatchHistoryFilter.All) }

    LaunchedEffect(Unit) {
        WatchedRepository.ensureLoaded()
        WatchProgressRepository.ensureLoaded()
    }

    ScreenActivityEffect(scrollToTopRequests) { screenActive ->
        if (!screenActive) return@ScreenActivityEffect
        scrollToTopRequests.collect {
            gridState.animateScrollToItem(0)
        }
    }

    val watchedUiState by WatchedRepository.uiState.collectAsStateWithLifecycle()
    val watchProgressUiState by WatchProgressRepository.uiState.collectAsStateWithLifecycle()
    val fullyWatchedSeriesKeys by WatchedRepository.fullyWatchedSeriesKeys.collectAsStateWithLifecycle()

    val allItems = remember(watchedUiState.items, watchProgressUiState.entries) {
        buildWatchHistorySection(
            watchedItems = watchedUiState.items,
            watchProgressEntries = watchProgressUiState.entries,
        )?.items.orEmpty()
    }
    val movieCount = remember(allItems) { allItems.count { it.type.equals("movie", ignoreCase = true) } }
    val seriesCount = remember(allItems) { allItems.count { !it.type.equals("movie", ignoreCase = true) } }
    val filteredItems = remember(allItems, selectedFilter) {
        when (selectedFilter) {
            WatchHistoryFilter.All -> allItems
            WatchHistoryFilter.Movies -> allItems.filter { it.type.equals("movie", ignoreCase = true) }
            WatchHistoryFilter.Series -> allItems.filter { !it.type.equals("movie", ignoreCase = true) }
        }
    }
    val keyedItems = remember(filteredItems) {
        filteredItems.withDuplicateSafeLazyKeys { it.stableKey() }
    }

    val tokens = MaterialTheme.nuvio
    val safeBottom = nuvioSafeBottomPadding()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val horizontalPadding = homeSectionHorizontalPaddingForWidth(maxWidth.value)
        val columns = posterGridColumnCountForViewport(
            screenWidth = maxWidth,
            screenHeight = maxHeight,
            basePosterWidthDp = posterCardStyle.widthDp,
            useDesktopSizing = isDesktop,
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = topChromePadding,
                bottom = safeBottom + 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "history_header", span = { GridItemSpan(maxLineSpan) }) {
                NuvioScreenHeader(
                    title = "History",
                    includeStatusBarPadding = topChromePadding == 0.dp,
                )
            }

            if (allItems.isNotEmpty()) {
                item(key = "history_filters", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WatchHistoryFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                WatchHistoryFilter.All -> allItems.size
                                WatchHistoryFilter.Movies -> movieCount
                                WatchHistoryFilter.Series -> seriesCount
                            }
                            val selected = selectedFilter == filter
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) {
                                    tokens.colors.accent
                                } else {
                                    tokens.colors.surfaceElevated
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { selectedFilter = filter },
                            ) {
                                Text(
                                    text = "${filter.label} ($count)",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (selected) {
                                        tokens.colors.onAccent
                                    } else {
                                        tokens.colors.textSecondary
                                    },
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item(key = "history_empty", span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 80.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = tokens.colors.textSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "No watch history yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.colors.textPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Movies and shows you watch will appear here",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.colors.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = keyedItems,
                    key = { it.lazyKey },
                    contentType = { "poster" },
                ) { keyedItem ->
                    val item = keyedItem.value
                    val isWatched = WatchingState.isPosterWatched(
                        watchedKeys = watchedUiState.watchedKeys,
                        item = item,
                        fullyWatchedSeriesKeys = fullyWatchedSeriesKeys,
                    )
                    val itemOnClick = remember(onPosterClick, item) {
                        onPosterClick?.let { cb -> { cb(item) } }
                    }
                    val itemOnLongClick = remember(onPosterLongClick, item) {
                        onPosterLongClick?.let { cb -> { cb(item) } }
                    }
                    HomePosterCard(
                        item = item,
                        useLandscapeBackdropMode = posterCardStyle.catalogLandscapeModeEnabled,
                        isWatched = isWatched,
                        onClick = itemOnClick,
                        onLongClick = itemOnLongClick,
                    )
                }
            }
        }
    }
}
