package com.spiroganas.whattoignore.ui.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spiroganas.whattoignore.core.Clock
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.core.OffsetClock
import com.spiroganas.whattoignore.data.RuleSnapshotProvider
import com.spiroganas.whattoignore.engine.BlockDecider
import com.spiroganas.whattoignore.engine.BlockDecision
import com.spiroganas.whattoignore.work.ExpirySweeper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DebugUiState(
    val url: String = "",
    val decision: BlockDecision? = null,
    val clockOffsetMillis: Long = 0L,
)

/** Debug-only "Would this be blocked?" checker and clock controls. */
class DebugViewModel(
    private val snapshots: RuleSnapshotProvider,
    private val clock: Clock,
    private val debugClock: OffsetClock?,
    private val sweeper: ExpirySweeper,
) : ViewModel() {
    private val state = MutableStateFlow(DebugUiState(clockOffsetMillis = debugClock?.offsetMillis ?: 0L))
    val uiState: StateFlow<DebugUiState> = state.asStateFlow()

    fun setUrl(url: String) {
        state.update { it.copy(url = url, decision = null) }
    }

    /** Runs the typed text through the same decision logic the blocking engine uses. */
    fun check() {
        viewModelScope.launch {
            val decision = BlockDecider.decideForUrlBar(snapshots.current(), clock.now(), state.value.url)
            state.update { it.copy(decision = decision) }
        }
    }

    /** Moves the app's clock forward by the loosening delay, then sweeps. */
    fun advanceClock() = shiftClock { it + DelayPolicy.LOOSEN_DELAY.inWholeMilliseconds }

    fun resetClock() = shiftClock { 0L }

    private fun shiftClock(change: (Long) -> Long) {
        val target = debugClock ?: return
        target.offsetMillis = change(target.offsetMillis)
        state.update { it.copy(clockOffsetMillis = target.offsetMillis, decision = null) }
        viewModelScope.launch { sweeper.sweep() }
    }
}
