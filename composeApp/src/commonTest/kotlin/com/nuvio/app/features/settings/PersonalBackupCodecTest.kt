package com.nuvio.app.features.settings

import com.nuvio.app.features.addons.AddonsUiState
import com.nuvio.app.features.addons.ManagedAddon
import com.nuvio.app.features.plugins.PluginRepositoryItem
import com.nuvio.app.features.plugins.PluginScraper
import com.nuvio.app.features.plugins.PluginsUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PersonalBackupCodecTest {
    @Test
    fun roundTripsAddonsAndPluginsPayload() {
        val original = PersonalBackupPayload(
            version = 1,
            addons = listOf(
                PersonalBackupAddon("https://addon-one.example/manifest.json", enabled = true),
                PersonalBackupAddon("https://addon-two.example/manifest.json", enabled = false),
            ),
            pluginsEnabled = true,
            groupStreamsByRepository = true,
            pluginRepositories = listOf("https://plugins.example/manifest.json"),
            disabledScraperIds = listOf("scraper_a", "scraper_b"),
        )

        val encoded = encodePersonalBackup(original)
        val decoded = decodePersonalBackup(encoded)
        assertTrue(decoded.isSuccess)
        assertEquals(original, decoded.getOrThrow())
    }

    @Test
    fun buildPayloadDeduplicatesUrlsAndCapturesDisabledScrapers() {
        val addonsState = AddonsUiState(
            addons = listOf(
                ManagedAddon(manifestUrl = "https://a.example/manifest.json", enabled = true),
                ManagedAddon(manifestUrl = "HTTPS://A.EXAMPLE/manifest.json", enabled = false),
                ManagedAddon(manifestUrl = "https://b.example/manifest.json", enabled = false),
            ),
        )
        val pluginsState = PluginsUiState(
            pluginsEnabled = false,
            groupStreamsByRepository = true,
            repositories = listOf(
                PluginRepositoryItem(manifestUrl = "https://repo.example/manifest.json", name = "Repo 1"),
                PluginRepositoryItem(manifestUrl = "https://repo.example/manifest.json", name = "Repo Dup"),
            ),
            scrapers = listOf(
                PluginScraper(
                    id = "s1",
                    repositoryUrl = "https://repo.example/manifest.json",
                    name = "S1",
                    description = "",
                    version = "1",
                    filename = "s1.js",
                    supportedTypes = listOf("movie"),
                    enabled = false,
                    manifestEnabled = true,
                    code = "",
                ),
                PluginScraper(
                    id = "s2",
                    repositoryUrl = "https://repo.example/manifest.json",
                    name = "S2",
                    description = "",
                    version = "1",
                    filename = "s2.js",
                    supportedTypes = listOf("movie"),
                    enabled = true,
                    manifestEnabled = true,
                    code = "",
                ),
            ),
        )

        val payload = buildPersonalBackupPayload(addonsState, pluginsState)
        assertEquals(2, payload.addons.size)
        assertEquals(listOf("https://repo.example/manifest.json"), payload.pluginRepositories)
        assertEquals(false, payload.pluginsEnabled)
        assertEquals(true, payload.groupStreamsByRepository)
        assertEquals(listOf("s1"), payload.disabledScraperIds)
    }

    @Test
    fun decodeRejectsBlankOrEmptyPayload() {
        assertTrue(decodePersonalBackup("").isFailure)
        assertTrue(decodePersonalBackup("not json").isFailure)
        assertTrue(decodePersonalBackup("""{"version":1,"addons":[],"pluginRepositories":[]}""").isFailure)
    }
}
