package com.spiroganas.whattoignore.ui.block

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.spiroganas.whattoignore.R
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.engine.BlockPageInfo
import com.spiroganas.whattoignore.engine.BlockReason
import com.spiroganas.whattoignore.ui.common.formatHoursMinutes

/** The block page: what is blocked, why, when it unblocks, and one way out. */
@Composable
fun BlockScreen(
    info: BlockPageInfo,
    remaining: HoursMinutes?,
    supportedBrowsers: List<String>,
    onGoHome: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.block_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = info.name,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text =
                    when (info.reason) {
                        BlockReason.LISTED_SITE -> {
                            stringResource(R.string.block_reason_site)
                        }

                        BlockReason.LISTED_APP -> {
                            stringResource(R.string.block_reason_app)
                        }

                        BlockReason.UNSUPPORTED_BROWSER -> {
                            stringResource(R.string.block_reason_browser, supportedBrowsers.joinToString(", "))
                        }
                    },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            remaining?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.status_unblocks_in, formatHoursMinutes(it)),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(32.dp))
            Button(onClick = onGoHome, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.block_go_home))
            }
        }
    }
}
