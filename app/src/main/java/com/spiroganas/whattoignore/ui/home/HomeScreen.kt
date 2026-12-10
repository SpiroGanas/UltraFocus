package com.spiroganas.whattoignore.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.spiroganas.whattoignore.R
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.ui.common.formatHoursMinutes

private data class RemoveTarget(
    val key: String,
    val name: String,
    val isApp: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    actions: HomeActions,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    appIcon: @Composable (String) -> Unit = {},
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(TAB_WEBSITES) }
    var removeTarget by remember { mutableStateOf<RemoveTarget?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = actions.onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = if (selectedTab == TAB_WEBSITES) actions.onAddWebsite else actions.onAddApps,
            ) {
                val description =
                    stringResource(if (selectedTab == TAB_WEBSITES) R.string.add_website_title else R.string.add_apps)
                Icon(Icons.Filled.Add, contentDescription = description)
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            StatusBannerCard(state.banner, actions.onFixAccessibility)
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == TAB_WEBSITES,
                    onClick = { selectedTab = TAB_WEBSITES },
                    text = { Text(stringResource(R.string.tab_websites)) },
                )
                Tab(
                    selected = selectedTab == TAB_APPS,
                    onClick = { selectedTab = TAB_APPS },
                    text = { Text(stringResource(R.string.tab_apps)) },
                )
            }
            if (selectedTab == TAB_WEBSITES) {
                EntryList(
                    isEmpty = state.loaded && state.sites.isEmpty(),
                    emptyText = stringResource(R.string.websites_empty),
                ) {
                    items(state.sites, key = { it.domain }) { site ->
                        EntryRow(
                            name = site.domain,
                            supporting = null,
                            pending = site.pending,
                            onRemove = { removeTarget = RemoveTarget(site.domain, site.domain, isApp = false) },
                            onCancel = { actions.onCancelSiteRemoval(site.domain) },
                        )
                    }
                }
            } else {
                EntryList(
                    isEmpty = state.loaded && state.apps.isEmpty(),
                    emptyText = stringResource(R.string.apps_empty),
                ) {
                    items(state.apps, key = { it.packageName }) { app ->
                        EntryRow(
                            name = app.label,
                            supporting = if (app.installed) null else stringResource(R.string.app_not_installed),
                            pending = app.pending,
                            onRemove = { removeTarget = RemoveTarget(app.packageName, app.label, isApp = true) },
                            onCancel = { actions.onCancelAppRemoval(app.packageName, app.label) },
                            leading = { appIcon(app.packageName) },
                        )
                    }
                }
            }
        }
    }

    removeTarget?.let { target ->
        RemoveConfirmationDialog(
            name = target.name,
            onConfirm = {
                if (target.isApp) actions.onRemoveApp(target.key) else actions.onRemoveSite(target.key)
                removeTarget = null
            },
            onDismiss = { removeTarget = null },
        )
    }

    if (state.addDialog.visible) {
        AddWebsiteDialog(
            error = state.addDialog.error,
            onInputChanged = actions.onAddInputChanged,
            onSubmit = actions.onSubmitWebsite,
            onDismiss = actions.onDismissAddWebsite,
        )
    }
}

@Composable
private fun StatusBannerCard(
    banner: StatusBanner,
    onFixAccessibility: () -> Unit,
) {
    val text =
        when (banner) {
            StatusBanner.Active -> {
                stringResource(R.string.banner_active)
            }

            StatusBanner.Paused -> {
                stringResource(R.string.banner_paused)
            }

            is StatusBanner.PausePending -> {
                stringResource(R.string.banner_pause_pending, formatHoursMinutes(banner.remaining))
            }

            StatusBanner.ServiceOff -> {
                stringResource(R.string.banner_service_off)
            }
        }
    val colors =
        if (banner == StatusBanner.Active) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        }
    val modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    val content: @Composable () -> Unit = {
        Text(text = text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
    }
    if (banner == StatusBanner.ServiceOff) {
        Card(onClick = onFixAccessibility, colors = colors, modifier = modifier) { content() }
    } else {
        Card(colors = colors, modifier = modifier) { content() }
    }
}

@Composable
private fun EntryList(
    isEmpty: Boolean,
    emptyText: String,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    if (isEmpty) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(emptyText, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 88.dp),
            content = content,
        )
    }
}

@Composable
private fun EntryRow(
    name: String,
    supporting: String?,
    pending: HoursMinutes?,
    onRemove: () -> Unit,
    onCancel: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val status =
        if (pending == null) {
            stringResource(R.string.status_blocked)
        } else {
            stringResource(R.string.status_unblocks_in, formatHoursMinutes(pending))
        }
    ListItem(
        headlineContent = { Text(name) },
        supportingContent = { Text(listOfNotNull(status, supporting).joinToString(" · ")) },
        leadingContent =
            if (leading != null) {
                { Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { leading() } }
            } else {
                null
            },
        trailingContent = {
            Row(horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (pending == null) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.remove_entry, name))
                    }
                } else {
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                }
            }
        },
    )
    HorizontalDivider()
}

@Composable
private fun RemoveConfirmationDialog(
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remove_title, name)) },
        text = { Text(stringResource(R.string.remove_message)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.remove)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.keep_blocked)) } },
    )
}

private const val TAB_WEBSITES = 0
private const val TAB_APPS = 1
