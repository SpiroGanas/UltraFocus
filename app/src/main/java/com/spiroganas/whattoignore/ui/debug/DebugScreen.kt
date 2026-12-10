package com.spiroganas.whattoignore.ui.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.spiroganas.whattoignore.R
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.engine.AllowReason
import com.spiroganas.whattoignore.engine.BlockDecision
import com.spiroganas.whattoignore.engine.BlockReason
import com.spiroganas.whattoignore.ui.common.formatHoursMinutes
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugScreen(
    state: DebugUiState,
    onUrlChange: (String) -> Unit,
    onCheck: () -> Unit,
    onAdvanceClock: () -> Unit,
    onResetClock: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.debug_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.url,
                onValueChange = onUrlChange,
                label = { Text(stringResource(R.string.debug_url_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = onCheck, enabled = state.url.isNotBlank()) { Text(stringResource(R.string.debug_check)) }
            state.decision?.let { Text(decisionText(it), style = MaterialTheme.typography.titleMedium) }
            Text(
                stringResource(
                    R.string.debug_clock_offset,
                    formatHoursMinutes(HoursMinutes.roundedUp(state.clockOffsetMillis.milliseconds)),
                ),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onAdvanceClock) { Text(stringResource(R.string.debug_advance_clock)) }
                OutlinedButton(onClick = onResetClock) { Text(stringResource(R.string.debug_reset_clock)) }
            }
        }
    }
}

@Composable
private fun decisionText(decision: BlockDecision): String =
    when (decision) {
        is BlockDecision.Block -> {
            when (decision.reason) {
                BlockReason.LISTED_SITE -> stringResource(R.string.debug_blocked_site, decision.rule)
                BlockReason.LISTED_APP -> stringResource(R.string.debug_blocked_app, decision.rule)
                BlockReason.UNSUPPORTED_BROWSER -> stringResource(R.string.debug_blocked_browser)
            }
        }

        is BlockDecision.Allow -> {
            when (decision.reason) {
                AllowReason.BLOCKING_OFF -> stringResource(R.string.debug_not_blocked_paused)
                AllowReason.NOT_A_WEB_ADDRESS -> stringResource(R.string.debug_not_a_web_address)
                AllowReason.NOT_LISTED -> stringResource(R.string.debug_not_blocked)
            }
        }
    }
