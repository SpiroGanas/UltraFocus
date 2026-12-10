package com.spiroganas.whattoignore.ui.debug

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.core.OffsetClock
import com.spiroganas.whattoignore.data.BlockListRepository
import com.spiroganas.whattoignore.data.RuleSnapshotProvider
import com.spiroganas.whattoignore.data.SettingsRepository
import com.spiroganas.whattoignore.data.db.AppDatabase
import com.spiroganas.whattoignore.engine.AllowReason
import com.spiroganas.whattoignore.engine.BlockDecision
import com.spiroganas.whattoignore.engine.BlockReason
import com.spiroganas.whattoignore.testutil.FakeClock
import com.spiroganas.whattoignore.testutil.MainDispatcherRule
import com.spiroganas.whattoignore.testutil.inMemoryDatabase
import com.spiroganas.whattoignore.testutil.testSettingsStore
import com.spiroganas.whattoignore.work.ExpirySweeper
import com.spiroganas.whattoignore.work.UnblockEvent
import com.spiroganas.whattoignore.work.UnblockNotifier
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DebugViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val clock = OffsetClock(FakeClock())

    // The sweep runs in the background; a channel lets the test wait for its notice.
    private val notices = Channel<UnblockEvent>(Channel.UNLIMITED)
    private val notifier = UnblockNotifier { notices.trySend(it) }
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        database = inMemoryDatabase()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `checker uses the real rules and the clock can be fast-forwarded`() =
        runTest {
            val blockList = BlockListRepository(database, clock)
            val settings = SettingsRepository(testSettingsStore(folder.root, backgroundScope), clock)
            val snapshots = RuleSnapshotProvider(blockList, settings, backgroundScope)
            val vm = DebugViewModel(snapshots, clock, clock, ExpirySweeper(blockList, settings, clock, notifier))

            blockList.addSite("reddit.com")
            blockList.requestSiteRemoval("reddit.com")
            snapshots.snapshot.first { it.sites.isNotEmpty() }

            vm.setUrl("https://old.reddit.com/")
            vm.check()
            val blocked = vm.uiState.first { it.decision != null }.decision as BlockDecision.Block
            assertEquals(BlockReason.LISTED_SITE, blocked.reason)

            vm.advanceClock()
            assertEquals(DelayPolicy.LOOSEN_DELAY.inWholeMilliseconds, vm.uiState.value.clockOffsetMillis)
            assertNull(vm.uiState.value.decision)
            snapshots.snapshot.first { it.sites.isEmpty() }
            assertEquals(UnblockEvent.SiteUnblocked("reddit.com"), notices.receive())

            vm.check()
            assertEquals(
                BlockDecision.Allow(AllowReason.NOT_LISTED),
                vm.uiState.first { it.decision != null }.decision,
            )

            vm.resetClock()
            assertEquals(0L, vm.uiState.value.clockOffsetMillis)
        }

    @Test
    fun `clock controls do nothing without a debug clock`() =
        runTest {
            val blockList = BlockListRepository(database, clock)
            val settings = SettingsRepository(testSettingsStore(folder.root, backgroundScope), clock)
            val snapshots = RuleSnapshotProvider(blockList, settings, backgroundScope)
            val vm = DebugViewModel(snapshots, clock, null, ExpirySweeper(blockList, settings, clock, notifier))
            vm.advanceClock()
            assertEquals(0L, vm.uiState.value.clockOffsetMillis)
            assertTrue(notices.tryReceive().isFailure)
        }
}
