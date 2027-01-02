package com.nuvio.app.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nuvio.app.core.build.AppFeaturePolicy
import com.nuvio.app.core.ui.NuvioToastController
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.addons.AddonRepository
import com.nuvio.app.features.plugins.PluginRepository
import com.nuvio.app.features.search.SearchHistoryRepository
import kotlinx.coroutines.launch
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.collections_header
import nuvio.composeapp.generated.resources.compose_settings_page_addons
import nuvio.composeapp.generated.resources.compose_settings_page_catalogs
import nuvio.composeapp.generated.resources.compose_settings_page_media_servers
import nuvio.composeapp.generated.resources.compose_settings_page_plugins
import nuvio.composeapp.generated.resources.settings_content_discovery_addons_description
import nuvio.composeapp.generated.resources.settings_content_discovery_addons_description_appstore
import nuvio.composeapp.generated.resources.settings_content_discovery_catalogs_description
import nuvio.composeapp.generated.resources.settings_content_discovery_collections_description
import nuvio.composeapp.generated.resources.settings_content_discovery_media_servers_description
import nuvio.composeapp.generated.resources.settings_content_discovery_plugins_description
import nuvio.composeapp.generated.resources.settings_content_discovery_section_home
import nuvio.composeapp.generated.resources.settings_content_discovery_section_sources
import nuvio.composeapp.generated.resources.settings_content_discovery_section_search
import nuvio.composeapp.generated.resources.settings_content_discovery_recent_searches
import nuvio.composeapp.generated.resources.settings_content_discovery_recent_searches_description
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.contentDiscoveryContent(
    isTablet: Boolean,
    showPluginsEntry: Boolean,
    onAddonsClick: () -> Unit,
    onPluginsClick: () -> Unit,
    onMediaServersClick: () -> Unit,
    onCatalogsClick: () -> Unit,
    onCollectionsClick: () -> Unit,
) {
    item {
        val recentSearchesEnabled by remember {
            SearchHistoryRepository.ensureLoaded()
            SearchHistoryRepository.enabled
        }.collectAsStateWithLifecycle()

        SettingsSection(
            title = stringResource(Res.string.settings_content_discovery_section_search),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsSwitchRow(
                    title = stringResource(Res.string.settings_content_discovery_recent_searches),
                    description = stringResource(Res.string.settings_content_discovery_recent_searches_description),
                    checked = recentSearchesEnabled,
                    isTablet = isTablet,
                    onCheckedChange = SearchHistoryRepository::setEnabled,
                )
            }
        }
    }

    item {
        SettingsSection(
            title = stringResource(Res.string.settings_content_discovery_section_sources),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_addons),
                    description = stringResource(
                        if (AppFeaturePolicy.personalMediaAddonCopyEnabled) {
                            Res.string.settings_content_discovery_addons_description_appstore
                        } else {
                            Res.string.settings_content_discovery_addons_description
                        },
                    ),
                    isTablet = isTablet,
                    onClick = onAddonsClick,
                )
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_media_servers),
                    description = stringResource(Res.string.settings_content_discovery_media_servers_description),
                    isTablet = isTablet,
                    onClick = onMediaServersClick,
                )
                if (showPluginsEntry) {
                    SettingsNavigationRow(
                        title = stringResource(Res.string.compose_settings_page_plugins),
                        description = stringResource(Res.string.settings_content_discovery_plugins_description),
                        isTablet = isTablet,
                        onClick = onPluginsClick,
                    )
                }
            }
        }
    }

    item {
        val scope = rememberCoroutineScope()
        val clipboard = LocalClipboardManager.current
        val tokens = MaterialTheme.nuvio
        var showExportDialog by remember { mutableStateOf(false) }
        var exportJson by remember { mutableStateOf("") }
        var exportSummary by remember { mutableStateOf("") }
        var showImportDialog by remember { mutableStateOf(false) }
        var importText by remember { mutableStateOf("") }
        var importError by remember { mutableStateOf<String?>(null) }
        var isImporting by remember { mutableStateOf(false) }

        SettingsSection(
            title = "Import / Export",
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = "Export Add-ons & Plugins",
                    description = "Copy a JSON backup of your installed add-ons and plugin repositories",
                    isTablet = isTablet,
                    onClick = {
                        AddonRepository.initialize()
                        PluginRepository.initialize()
                        val payload = buildPersonalBackupPayload(
                            addonsState = AddonRepository.uiState.value,
                            pluginsState = PluginRepository.uiState.value,
                        )
                        exportSummary = "${payload.addons.size} add-ons · ${payload.pluginRepositories.size} plugin repos"
                        exportJson = encodePersonalBackup(payload)
                        showExportDialog = true
                    },
                )
                SettingsNavigationRow(
                    title = "Import Add-ons & Plugins",
                    description = "Restore add-ons and plugin repositories from a JSON backup",
                    isTablet = isTablet,
                    onClick = {
                        importError = null
                        importText = ""
                        showImportDialog = true
                    },
                )
            }
        }

        if (showExportDialog) {
            AlertDialog(
                onDismissRequest = { showExportDialog = false },
                containerColor = tokens.colors.surfaceElevated,
                title = {
                    Text(
                        text = "Export Add-ons & Plugins",
                        color = tokens.colors.textPrimary,
                    )
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = exportSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.colors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 260.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tokens.colors.background)
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            SelectionContainer {
                                Text(
                                    text = exportJson,
                                    color = tokens.colors.textPrimary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(exportJson))
                            NuvioToastController.show("Backup copied to clipboard")
                        },
                    ) {
                        Text("Copy JSON", color = tokens.colors.accent)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExportDialog = false }) {
                        Text("Close", color = tokens.colors.textSecondary)
                    }
                },
            )
        }

        if (showImportDialog) {
            AlertDialog(
                onDismissRequest = { if (!isImporting) showImportDialog = false },
                containerColor = tokens.colors.surfaceElevated,
                title = {
                    Text(
                        text = "Import Add-ons & Plugins",
                        color = tokens.colors.textPrimary,
                    )
                },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = importText,
                            onValueChange = {
                                importText = it
                                importError = null
                            },
                            enabled = !isImporting,
                            label = { Text("Backup JSON") },
                            placeholder = { Text("Paste exported JSON here") },
                            minLines = 5,
                            maxLines = 10,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (isImporting) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Importing add-ons and plugins...",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.colors.textSecondary,
                            )
                        } else if (importError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = importError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.colors.danger,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !isImporting,
                        onClick = {
                            val decoded = decodePersonalBackup(importText)
                            val payload = decoded.getOrElse { error ->
                                importError = error.message ?: "Invalid backup JSON."
                                return@TextButton
                            }
                            isImporting = true
                            importError = null
                            scope.launch {
                                val summary = runCatching { importPersonalBackup(payload) }
                                isImporting = false
                                summary.fold(
                                    onSuccess = {
                                        showImportDialog = false
                                        NuvioToastController.show(it.formatSummary(), 4_000L)
                                    },
                                    onFailure = { error ->
                                        importError = error.message ?: "Import failed."
                                    },
                                )
                            }
                        },
                    ) {
                        Text(
                            text = if (isImporting) "Importing..." else "Import",
                            color = tokens.colors.accent,
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isImporting,
                        onClick = {
                            if (importText.isBlank()) {
                                val pasted = clipboard.getText()?.text.orEmpty()
                                if (pasted.isNotBlank()) {
                                    importText = pasted
                                    importError = null
                                } else {
                                    showImportDialog = false
                                }
                            } else {
                                showImportDialog = false
                            }
                        },
                    ) {
                        Text(
                            text = if (importText.isBlank()) "Paste" else "Cancel",
                            color = tokens.colors.textSecondary,
                        )
                    }
                },
            )
        }
    }

    item {
        SettingsSection(
            title = stringResource(Res.string.settings_content_discovery_section_home),
            isTablet = isTablet,
        ) {
            SettingsGroup(isTablet = isTablet) {
                SettingsNavigationRow(
                    title = stringResource(Res.string.compose_settings_page_catalogs),
                    description = stringResource(Res.string.settings_content_discovery_catalogs_description),
                    isTablet = isTablet,
                    onClick = onCatalogsClick,
                )
                SettingsNavigationRow(
                    title = stringResource(Res.string.collections_header),
                    description = stringResource(Res.string.settings_content_discovery_collections_description),
                    isTablet = isTablet,
                    onClick = onCollectionsClick,
                )
            }
        }
    }
}
