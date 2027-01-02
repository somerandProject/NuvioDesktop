package com.nuvio.app.features.settings

import com.nuvio.app.features.addons.AddAddonResult
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.addons.AddonsUiState
import com.nuvio.app.features.plugins.AddPluginRepositoryResult
import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.plugins.PluginsUiState
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class PersonalBackupAddon(
    val manifestUrl: String,
    val enabled: Boolean = true,
)

@Serializable
data class PersonalBackupPayload(
    val version: Int = 1,
    val addons: List<PersonalBackupAddon> = emptyList(),
    val pluginsEnabled: Boolean = true,
    val groupStreamsByRepository: Boolean = false,
    val pluginRepositories: List<String> = emptyList(),
    val disabledScraperIds: List<String> = emptyList(),
)

data class PersonalBackupImportSummary(
    val addonsAdded: Int = 0,
    val addonsExisting: Int = 0,
    val addonsFailed: Int = 0,
    val reposAdded: Int = 0,
    val reposExisting: Int = 0,
    val reposFailed: Int = 0,
) {
    fun formatSummary(): String = buildString {
        append("Add-ons: +$addonsAdded")
        if (addonsExisting > 0) append(" ($addonsExisting kept)")
        if (addonsFailed > 0) append(", $addonsFailed failed")
        append(" · Plugins: +$reposAdded")
        if (reposExisting > 0) append(" ($reposExisting kept)")
        if (reposFailed > 0) append(", $reposFailed failed")
    }
}

private val personalBackupJson = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = true
}

internal fun buildPersonalBackupPayload(
    addonsState: AddonsUiState,
    pluginsState: PluginsUiState,
): PersonalBackupPayload {
    val addons = addonsState.addons
        .mapNotNull { addon ->
            val url = addon.manifestUrl.trim()
            if (url.isEmpty()) null else PersonalBackupAddon(manifestUrl = url, enabled = addon.enabled)
        }
        .distinctBy { it.manifestUrl.lowercase() }

    val pluginRepositories = pluginsState.repositories
        .map { it.manifestUrl.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }

    val disabledScraperIds = pluginsState.scrapers
        .filter { !it.enabled }
        .map { it.id.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

    return PersonalBackupPayload(
        version = 1,
        addons = addons,
        pluginsEnabled = pluginsState.pluginsEnabled,
        groupStreamsByRepository = pluginsState.groupStreamsByRepository,
        pluginRepositories = pluginRepositories,
        disabledScraperIds = disabledScraperIds,
    )
}

internal fun encodePersonalBackup(payload: PersonalBackupPayload): String =
    personalBackupJson.encodeToString(payload)

internal fun decodePersonalBackup(rawJson: String): Result<PersonalBackupPayload> {
    val trimmed = rawJson.trim()
    if (trimmed.isEmpty()) {
        return Result.failure(IllegalArgumentException("Backup JSON is empty."))
    }
    return runCatching {
        personalBackupJson.decodeFromString<PersonalBackupPayload>(trimmed)
    }.fold(
        onSuccess = { payload ->
            if (payload.addons.isEmpty() && payload.pluginRepositories.isEmpty()) {
                Result.failure(IllegalArgumentException("Backup contains no add-ons or plugin repositories."))
            } else {
                Result.success(payload)
            }
        },
        onFailure = { error ->
            Result.failure(IllegalArgumentException(error.message ?: "Invalid backup JSON."))
        },
    )
}

internal suspend fun importPersonalBackup(payload: PersonalBackupPayload): PersonalBackupImportSummary {
    AddonRepository.initialize()
    PluginRepository.initialize()

    var addonsAdded = 0
    var addonsExisting = 0
    var addonsFailed = 0

    val existingAddonUrls = AddonRepository.uiState.value.addons
        .mapTo(mutableSetOf()) { it.manifestUrl.trim().lowercase() }

    for (addon in payload.addons) {
        val url = addon.manifestUrl.trim()
        if (url.isEmpty()) continue
        if (url.lowercase() in existingAddonUrls) {
            addonsExisting++
        } else {
            val result = when (val added = AddonRepository.addAddon(url)) {
                is AddAddonResult.Success -> added
                is AddAddonResult.TrackingConsentRequired -> AddonRepository.installWithTrackingConsent(added.manifest)
                is AddAddonResult.Error -> added
            }
            if (result is AddAddonResult.Success) {
                addonsAdded++
                existingAddonUrls.add(url.lowercase())
            } else {
                addonsFailed++
                continue
            }
        }
        AddonRepository.setAddonEnabled(url, addon.enabled)
    }

    PluginRepository.setPluginsEnabled(payload.pluginsEnabled)
    PluginRepository.setGroupStreamsByRepository(payload.groupStreamsByRepository)

    var reposAdded = 0
    var reposExisting = 0
    var reposFailed = 0

    val existingRepoUrls = PluginRepository.uiState.value.repositories
        .mapTo(mutableSetOf()) { it.manifestUrl.trim().lowercase() }

    for (rawUrl in payload.pluginRepositories) {
        val url = rawUrl.trim()
        if (url.isEmpty()) continue
        if (url.lowercase() in existingRepoUrls) {
            reposExisting++
        } else {
            when (PluginRepository.addRepository(url)) {
                is AddPluginRepositoryResult.Success -> {
                    reposAdded++
                    existingRepoUrls.add(url.lowercase())
                }
                is AddPluginRepositoryResult.Error -> reposFailed++
            }
        }
    }

    for (scraperId in payload.disabledScraperIds) {
        val id = scraperId.trim()
        if (id.isNotEmpty()) {
            PluginRepository.toggleScraper(id, false)
        }
    }

    return PersonalBackupImportSummary(
        addonsAdded = addonsAdded,
        addonsExisting = addonsExisting,
        addonsFailed = addonsFailed,
        reposAdded = reposAdded,
        reposExisting = reposExisting,
        reposFailed = reposFailed,
    )
}
