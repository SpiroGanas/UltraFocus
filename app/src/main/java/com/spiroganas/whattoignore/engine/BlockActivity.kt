package com.spiroganas.whattoignore.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spiroganas.whattoignore.WhatToIgnoreApp
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.ui.block.BlockScreen
import com.spiroganas.whattoignore.ui.common.tickerFlow
import com.spiroganas.whattoignore.ui.theme.WhatToIgnoreTheme

/** What the block page shows. */
data class BlockPageInfo(
    /** The blocked host or the app's name. */
    val name: String,
    val reason: BlockReason,
    /** When the block ends because of a pending change, or null when nothing is pending. */
    val unblocksAt: Long?,
)

/**
 * The full-screen block page. It runs in its own task, is kept out of
 * recents, and offers only one way out: the home screen. Back does the same,
 * so it can never reveal what was blocked.
 */
class BlockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val info = readInfo(intent)
        val clock = (application as WhatToIgnoreApp).container.clock
        onBackPressedDispatcher.addCallback(this) { goHome() }
        setContent {
            WhatToIgnoreTheme {
                val ticker = remember { tickerFlow(clock) }
                val now by ticker.collectAsStateWithLifecycle(clock.now())
                BlockScreen(
                    info = info,
                    remaining =
                        info.unblocksAt
                            ?.takeIf { it > now }
                            ?.let { HoursMinutes.roundedUp(DelayPolicy.remaining(now, it)) },
                    supportedBrowsers = BrowserRegistry.adapters.map { it.name },
                    onGoHome = ::goHome,
                )
            }
        }
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        finish()
    }

    companion object {
        private const val EXTRA_NAME = "name"
        private const val EXTRA_REASON = "reason"
        private const val EXTRA_UNBLOCKS_AT = "unblocks_at"
        private const val NO_TIME = Long.MIN_VALUE

        fun intent(
            context: Context,
            info: BlockPageInfo,
        ): Intent =
            Intent(context, BlockActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                ).putExtra(EXTRA_NAME, info.name)
                .putExtra(EXTRA_REASON, info.reason.name)
                .apply { info.unblocksAt?.let { putExtra(EXTRA_UNBLOCKS_AT, it) } }

        fun readInfo(intent: Intent): BlockPageInfo =
            BlockPageInfo(
                name = intent.getStringExtra(EXTRA_NAME).orEmpty(),
                reason =
                    BlockReason.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_REASON) }
                        ?: BlockReason.LISTED_APP,
                unblocksAt = intent.getLongExtra(EXTRA_UNBLOCKS_AT, NO_TIME).takeIf { it != NO_TIME },
            )
    }
}
