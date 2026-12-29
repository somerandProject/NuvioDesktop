package com.nuvio.app.features.player

import com.nuvio.app.features.streams.AddonStreamGroup
import com.nuvio.app.features.streams.StreamBehaviorHints
import com.nuvio.app.features.streams.StreamItem
import com.nuvio.app.features.streams.StreamsUiState
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerNextEpisodeStreamSelectionTest {
    @Test
    fun `selection timeout keeps waiting while matching source is loading`() {
        val unrelated = stream("Fast", "fast", "other")
        val matching = stream("Current", "current", "current")
        val coordinator = NextEpisodeStreamSelectionCoordinator(
            selectAfterDelay = { streams -> streams.firstOrNull { it.behaviorHints.bingeGroup == "current" } },
            selectPreferred = { streams -> streams.firstOrNull { it.behaviorHints.bingeGroup == "current" } },
        )
        val partialState = StreamsUiState(
            groups = listOf(
                AddonStreamGroup("Fast", "fast", listOf(unrelated)),
                AddonStreamGroup("Current", "current", emptyList(), isLoading = true),
            ),
            isAnyLoading = true,
        )

        assertEquals(NextEpisodeStreamSelectionDecision.Waiting, coordinator.onStreamsChanged(partialState))
        assertEquals(NextEpisodeStreamSelectionDecision.Waiting, coordinator.onSelectionDelayElapsed(partialState))

        val completedState = StreamsUiState(
            groups = listOf(
                AddonStreamGroup("Fast", "fast", listOf(unrelated)),
                AddonStreamGroup("Current", "current", listOf(matching)),
            ),
        )

        assertEquals(
            NextEpisodeStreamSelectionDecision.Selected(matching),
            coordinator.onStreamsChanged(completedState),
        )
    }

    @Test
    fun `selection timeout uses an available match without waiting for every source`() {
        val matching = stream("Current", "current", "current")
        val coordinator = NextEpisodeStreamSelectionCoordinator(
            selectAfterDelay = { streams -> streams.firstOrNull { it.behaviorHints.bingeGroup == "current" } },
            selectPreferred = { streams -> streams.firstOrNull { it.behaviorHints.bingeGroup == "current" } },
        )
        val partialState = StreamsUiState(
            groups = listOf(
                AddonStreamGroup("Current", "current", listOf(matching)),
                AddonStreamGroup("Slow", "slow", emptyList(), isLoading = true),
            ),
            isAnyLoading = true,
        )

        assertEquals(
            NextEpisodeStreamSelectionDecision.Selected(matching),
            coordinator.onSelectionDelayElapsed(partialState),
        )
    }

    @Test
    fun `completed source load without a match requires manual selection`() {
        val unrelated = stream("Fast", "fast", "other")
        val coordinator = NextEpisodeStreamSelectionCoordinator(
            selectAfterDelay = { streams -> streams.firstOrNull { it.behaviorHints.bingeGroup == "current" } },
            selectPreferred = { streams -> streams.firstOrNull { it.behaviorHints.bingeGroup == "current" } },
        )
        val completedState = StreamsUiState(
            groups = listOf(AddonStreamGroup("Fast", "fast", listOf(unrelated))),
        )

        assertEquals(
            NextEpisodeStreamSelectionDecision.ManualSelection,
            coordinator.onStreamsChanged(completedState),
        )
    }

    @Test
    fun `same provider stream is selected immediately while other sources load without bingeGroup`() {
        val unrelated = stream("Fast", "fast", bingeGroup = "")
        val sameProvider = stream("Circle FTP.", "plugin-circle", bingeGroup = "")
        val coordinator = NextEpisodeStreamSelectionCoordinator(
            selectAfterDelay = { null },
            selectPreferred = { null },
            selectFromProvider = { streams -> streams.firstOrNull { it.addonId == "plugin-circle" } },
        )
        val loadingState = StreamsUiState(
            groups = listOf(
                AddonStreamGroup("Fast", "fast", listOf(unrelated)),
                AddonStreamGroup("Circle FTP.", "plugin-circle", listOf(sameProvider)),
                AddonStreamGroup("Slow", "slow", emptyList(), isLoading = true),
            ),
            isAnyLoading = true,
        )

        assertEquals(
            NextEpisodeStreamSelectionDecision.Selected(sameProvider),
            coordinator.onStreamsChanged(loadingState),
        )
    }

    @Test
    fun `same provider stream wins over generic after-delay selection`() {
        val generic = stream("Other", "other", bingeGroup = "other")
        val sameProvider = stream("Circle FTP.", "plugin-circle", bingeGroup = "")
        val coordinator = NextEpisodeStreamSelectionCoordinator(
            selectAfterDelay = { streams -> streams.firstOrNull { it.addonId == "other" } },
            selectPreferred = { null },
            selectFromProvider = { streams -> streams.firstOrNull { it.addonId == "plugin-circle" } },
        )
        val partialState = StreamsUiState(
            groups = listOf(
                AddonStreamGroup("Other", "other", listOf(generic)),
                AddonStreamGroup("Circle FTP.", "plugin-circle", listOf(sameProvider)),
                AddonStreamGroup("Slow", "slow", emptyList(), isLoading = true),
            ),
            isAnyLoading = true,
        )

        assertEquals(
            NextEpisodeStreamSelectionDecision.Selected(sameProvider),
            coordinator.onSelectionDelayElapsed(partialState),
        )
    }

    private fun stream(addonName: String, addonId: String, bingeGroup: String): StreamItem = StreamItem(
        name = addonName,
        url = "https://example.com/$addonId.mp4",
        addonName = addonName,
        addonId = addonId,
        behaviorHints = StreamBehaviorHints(bingeGroup = bingeGroup),
    )
}
