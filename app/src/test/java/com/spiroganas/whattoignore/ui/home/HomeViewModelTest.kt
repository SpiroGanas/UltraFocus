package com.spiroganas.whattoignore.ui.home

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.core.DomainError
import com.spiroganas.whattoignore.core.HoursMinutes
import com.spiroganas.whattoignore.data.AppChoice
import com.spiroganas.whattoignore.data.BlockListRepository
import com.spiroganas.whattoignore.data.DelayedSetting
import com.spiroganas.whattoignore.data.SettingsRepository
import com.spiroganas.whattoignore.data.db.AppDatabase
import com.spiroganas.whattoignore.testutil.FakeClock
import com.spiroganas.whattoignore.testutil.MainDispatcherRule
import com.spiroganas.whattoignore.testutil.inMemoryDatabase
import com.spiroganas.whattoignore.testutil.testSettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes

@RunWith(AndroidJUnit4::class)
class HomeViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val clock = FakeClock()
    private val now = MutableStateFlow(clock.time)
    private val serviceEnabled = MutableStateFlow(true)
    private lateinit var database: AppDatabase
    private lateinit var blockList: BlockListRepository
    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        blockList = BlockListRepository(database, clock)
    }

    @After
    fun tearDown() = database.close()

    private fun TestScope.viewModel(): HomeViewModel {
        settings = SettingsRepository(testSettingsStore(folder.root, backgroundScope), clock)
        return HomeViewModel(blockList, settings, { it == "com.game" }, now, serviceEnabled)
    }

    private fun tick(minutes: Int) {
        clock.advanceBy(minutes.minutes)
        now.value = clock.time
    }

    @Test
    fun `starts with empty lists and active banner`() =
        runTest {
            val state = viewModel().uiState.first { it.loaded }
            assertEquals(StatusBanner.Active, state.banner)
            assertTrue(state.sites.isEmpty())
            assertTrue(state.apps.isEmpty())
        }

    @Test
    fun `adding a site closes the dialog and announces it`() =
        runTest {
            val vm = viewModel()
            vm.showAddDialog()
            assertTrue(
                vm.uiState
                    .first { it.loaded }
                    .addDialog.visible,
            )
            vm.messages.test {
                vm.addSite("https://www.reddit.com/r/all")
                assertEquals(HomeMessage.SiteAdded("reddit.com"), awaitItem())
            }
            // The site row and the closed dialog may arrive in separate emissions; wait for both.
            val state = vm.uiState.first { it.sites.isNotEmpty() && !it.addDialog.visible }
            assertEquals(listOf(SiteRow("reddit.com", null)), state.sites)
        }

    @Test
    fun `errors are shown in the dialog and cleared on edit`() =
        runTest {
            val vm = viewModel()
            vm.showAddDialog()
            vm.addSite("reddit")
            assertEquals(
                AddWebsiteError.Invalid(DomainError.SINGLE_LABEL),
                vm.uiState
                    .first { it.addDialog.error != null }
                    .addDialog.error,
            )
            vm.clearAddError()
            vm.addSite("reddit.com")
            vm.uiState.first { it.sites.isNotEmpty() }
            vm.showAddDialog()
            vm.addSite("reddit.com")
            assertEquals(
                AddWebsiteError.AlreadyListed("reddit.com"),
                vm.uiState
                    .first { it.addDialog.error != null }
                    .addDialog.error,
            )
            vm.dismissAddDialog()
            assertFalse(
                vm.uiState
                    .first { !it.addDialog.visible }
                    .addDialog.visible,
            )
        }

    @Test
    fun `removal shows a live countdown and can be cancelled`() =
        runTest {
            val vm = viewModel()
            blockList.addSite("reddit.com")
            vm.requestSiteRemoval("reddit.com")
            val started = vm.uiState.first { it.sites.any { s -> s.pending != null } }
            assertEquals(HoursMinutes(2, 0), started.sites.single().pending)
            tick(18)
            val later = vm.uiState.first { it.sites.firstOrNull()?.pending == HoursMinutes(1, 42) }
            assertEquals(HoursMinutes(1, 42), later.sites.single().pending)
            vm.messages.test {
                vm.cancelSiteRemoval("reddit.com")
                assertEquals(HomeMessage.RemovalCancelled("reddit.com"), awaitItem())
            }
            val cancelled = vm.uiState.first { it.sites.firstOrNull()?.let { s -> s.pending == null } == true }
            assertEquals(listOf(SiteRow("reddit.com", null)), cancelled.sites)
        }

    @Test
    fun `re-adding a site pending removal reports the cancellation`() =
        runTest {
            val vm = viewModel()
            blockList.addSite("reddit.com")
            blockList.requestSiteRemoval("reddit.com")
            vm.messages.test {
                vm.addSite("reddit.com")
                assertEquals(HomeMessage.RemovalCancelled("reddit.com"), awaitItem())
            }
        }

    @Test
    fun `entries disappear at their deadline without a sweep`() =
        runTest {
            val vm = viewModel()
            blockList.addSite("reddit.com")
            blockList.requestSiteRemoval("reddit.com")
            vm.uiState.first { it.sites.isNotEmpty() }
            tick(DelayPolicy.LOOSEN_DELAY.inWholeMinutes.toInt())
            assertTrue(
                vm.uiState
                    .first { it.sites.isEmpty() }
                    .sites
                    .isEmpty(),
            )
        }

    @Test
    fun `apps show install state and follow the removal rules`() =
        runTest {
            val vm = viewModel()
            blockList.addApps(listOf(AppChoice("com.game", "Game"), AppChoice("com.gone", "Gone")))
            val apps = vm.uiState.first { it.apps.size == 2 }.apps
            assertEquals(listOf(AppRow("com.game", "Game", true, null), AppRow("com.gone", "Gone", false, null)), apps)
            vm.requestAppRemoval("com.game")
            vm.uiState.first { it.apps.any { a -> a.pending != null } }
            vm.messages.test {
                vm.cancelAppRemoval("com.game", "Game")
                assertEquals(HomeMessage.RemovalCancelled("Game"), awaitItem())
            }
            vm.uiState.first { it.apps.all { a -> a.pending == null } }
        }

    @Test
    fun `banner shows pause states`() =
        runTest {
            val vm = viewModel()
            vm.uiState.first { it.loaded }
            settings.requestLoosen(DelayedSetting.BLOCKING)
            val pending = vm.uiState.first { it.banner is StatusBanner.PausePending }.banner
            assertEquals(StatusBanner.PausePending(HoursMinutes(2, 0)), pending)
            tick(DelayPolicy.LOOSEN_DELAY.inWholeMinutes.toInt())
            assertEquals(StatusBanner.Paused, vm.uiState.first { it.banner == StatusBanner.Paused }.banner)
        }

    @Test
    fun `banner warns when the accessibility service is off, unless blocking is paused`() =
        runTest {
            val vm = viewModel()
            serviceEnabled.value = false
            assertEquals(StatusBanner.ServiceOff, vm.uiState.first { it.banner == StatusBanner.ServiceOff }.banner)
            settings.requestLoosen(DelayedSetting.BLOCKING)
            assertEquals(StatusBanner.ServiceOff, vm.uiState.first { it.loaded }.banner)
            serviceEnabled.value = true
            vm.uiState.first { it.banner is StatusBanner.PausePending }
            serviceEnabled.value = false
            tick(DelayPolicy.LOOSEN_DELAY.inWholeMinutes.toInt())
            assertEquals(StatusBanner.Paused, vm.uiState.first { it.banner == StatusBanner.Paused }.banner)
        }
}
