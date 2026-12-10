package com.spiroganas.whattoignore.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.spiroganas.whattoignore.R
import com.spiroganas.whattoignore.data.DelayedSetting
import com.spiroganas.whattoignore.ui.common.formatHoursMinutes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    notificationsAllowed: Boolean,
    accessibilityEnabled: Boolean,
    versionName: String,
    actions: SettingsActions,
) {
    var confirmOff by remember { mutableStateOf<DelayedSetting?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            DelayedSwitchItem(
                title = stringResource(R.string.setting_blocking),
                offLabel = stringResource(R.string.setting_blocking_off),
                toggle = state.blocking,
                onTurnOn = { actions.onSetEnabled(DelayedSetting.BLOCKING, true) },
                onRequestOff = { confirmOff = DelayedSetting.BLOCKING },
                onCancel = { actions.onCancelPending(DelayedSetting.BLOCKING) },
            )
            DelayedSwitchItem(
                title = stringResource(R.string.setting_unsupported_browsers),
                offLabel = stringResource(R.string.setting_unsupported_browsers_off),
                toggle = state.blockUnsupportedBrowsers,
                onTurnOn = { actions.onSetEnabled(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS, true) },
                onRequestOff = { confirmOff = DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS },
                onCancel = { actions.onCancelPending(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS) },
            )
            HorizontalDivider()
            SectionHeader(stringResource(R.string.section_accessibility))
            ListItem(
                headlineContent = { Text(stringResource(R.string.accessibility_service)) },
                supportingContent = {
                    val status =
                        if (accessibilityEnabled) {
                            R.string.accessibility_service_on
                        } else {
                            R.string.accessibility_service_off
                        }
                    Text(stringResource(status))
                },
                trailingContent = {
                    TextButton(onClick = actions.onOpenAccessibility) { Text(stringResource(R.string.open)) }
                },
            )
            HorizontalDivider()
            SectionHeader(stringResource(R.string.section_browsers))
            ListItem(
                headlineContent = { Text(stringResource(R.string.supported_browsers)) },
                supportingContent = { Text(state.supportedBrowsers.joinToString(", ")) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.unsupported_browsers_installed)) },
                supportingContent = {
                    Text(
                        state.unsupportedBrowsers.joinToString(", ").ifEmpty {
                            stringResource(R.string.none)
                        },
                    )
                },
            )
            HorizontalDivider()
            SectionHeader(stringResource(R.string.section_notifications))
            ListItem(
                headlineContent = { Text(stringResource(R.string.notifications_unblock_notices)) },
                supportingContent = {
                    val status =
                        if (notificationsAllowed) R.string.notifications_allowed else R.string.notifications_not_allowed
                    Text(stringResource(status))
                },
                trailingContent = {
                    if (!notificationsAllowed) {
                        TextButton(onClick = actions.onRequestNotifications) { Text(stringResource(R.string.allow)) }
                    }
                },
            )
            HorizontalDivider()
            SectionHeader(stringResource(R.string.section_about))
            ListItem(
                headlineContent = { Text(stringResource(R.string.about_version)) },
                supportingContent = { Text(versionName) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.about_licence)) },
                supportingContent = { Text(stringResource(R.string.about_licence_value)) },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.about_source)) },
                supportingContent = { Text(stringResource(R.string.about_source_url)) },
                trailingContent = {
                    TextButton(onClick = actions.onOpenSource) { Text(stringResource(R.string.open)) }
                },
            )
            actions.onOpenDebug?.let { openDebug ->
                HorizontalDivider()
                SectionHeader(stringResource(R.string.section_debug))
                ListItem(
                    headlineContent = { Text(stringResource(R.string.debug_title)) },
                    trailingContent = { TextButton(onClick = openDebug) { Text(stringResource(R.string.open)) } },
                )
            }
        }
    }

    confirmOff?.let { setting ->
        AlertDialog(
            onDismissRequest = { confirmOff = null },
            title = {
                Text(
                    stringResource(
                        if (setting == DelayedSetting.BLOCKING) {
                            R.string.confirm_pause_title
                        } else {
                            R.string.confirm_unsupported_off_title
                        },
                    ),
                )
            },
            text = { Text(stringResource(R.string.confirm_loosen_message)) },
            confirmButton = {
                TextButton(onClick = {
                    actions.onSetEnabled(setting, false)
                    confirmOff = null
                }) { Text(stringResource(R.string.start_countdown)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOff = null }) { Text(stringResource(R.string.keep_on)) }
            },
        )
    }
}

@Composable
private fun DelayedSwitchItem(
    title: String,
    offLabel: String,
    toggle: ToggleUi,
    onTurnOn: () -> Unit,
    onRequestOff: () -> Unit,
    onCancel: () -> Unit,
) {
    val status =
        when {
            toggle.pendingOff != null -> stringResource(R.string.turns_off_in, formatHoursMinutes(toggle.pendingOff))
            toggle.on -> stringResource(R.string.on)
            else -> offLabel
        }
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(status) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (toggle.pendingOff != null) {
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                }
                Switch(
                    checked = toggle.on,
                    enabled = toggle.pendingOff == null,
                    onCheckedChange = { checked -> if (checked) onTurnOn() else onRequestOff() },
                )
            }
        },
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}
