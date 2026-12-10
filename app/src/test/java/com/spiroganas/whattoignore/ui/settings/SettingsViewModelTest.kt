package com.spiroganas.whattoignore.ui.settings

import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.data.DelayedSetting
import com.spiroganas.whattoignore.data.SettingsRepository
import com.spiroganas.whattoignore.system.InstalledBrowser
import com.spiroganas.whattoignore.testutil.FakeClock
import com.spiroganas.whattoignore.testutil.MainDispatcherRule
import com.spiroganas.whattoignore.testutil.testSettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val clock = FakeClock()
    private val now = MutableStateFlow(clock.time)
    private val browsers =
        listOf(
            InstalledBrowser("com.android.chrome", "Chrome", supported = true),
            InstalledBrowser("com.odd.browser", "Odd Browser", supported = false),
        )

    private fun TestScope.viewModel() =
        SettingsViewModel(
            SettingsRepository(testSettingsStore(folder.root, backgroundScope), clock),
            now,
            { browsers },
            mainDispatcher.dispatcher,
        )

    @Test
    fun `lists browsers and starts strict`() =
        runTest {
            val state = viewModel().uiState.first { it.unsupportedBrowsers.isNotEmpty() }
            assertEquals(listOf("Odd Browser"), state.unsupportedBrowsers)
            assertEquals(10, state.supportedBrowsers.size)
            assertEquals(ToggleUi(on = true, pendingOff = null), state.blocking)
            assertEquals(ToggleUi(on = true, pendingOff = null), state.blockUnsupportedBrowsers)
        }

    @Test
    fun `turning off counts down and can be cancelled or turned back on`() =
        runTest {
            val vm = viewModel()
            vm.setEnabled(DelayedSetting.BLOCKING, false)
            val pending = vm.uiState.first { it.blocking.pendingOff != null }.blocking
            assertEquals(ToggleUi(on = true, pendingOff = HoursMinutes(2, 0)), pending)
            vm.cancelPending(DelayedSetting.BLOCKING)
            vm.uiState.first { it.blocking.pendingOff == null }

            vm.setEnabled(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS, false)
            vm.uiState.first { it.blockUnsupportedBrowsers.pendingOff != null }
            clock.advanceBy(com.spiroganas.whattoignore.core.DelayPolicy.LOOSEN_DELAY)
            now.value = clock.time
            assertEquals(
                ToggleUi(on = false, pendingOff = null),
                vm.uiState.first { !it.blockUnsupportedBrowsers.on }.blockUnsupportedBrowsers,
            )
            vm.setEnabled(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS, true)
            vm.uiState.first { it.blockUnsupportedBrowsers.on }
        }
}
