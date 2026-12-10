package com.spiroganas.whattoignore.work

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.data.AppChoice
import com.spiroganas.whattoignore.data.BlockListRepository
import com.spiroganas.whattoignore.data.DelayedSetting
import com.spiroganas.whattoignore.data.RuleSnapshotProvider
import com.spiroganas.whattoignore.data.SettingsRepository
import com.spiroganas.whattoignore.data.db.AppDatabase
import com.spiroganas.whattoignore.engine.AllowReason
import com.spiroganas.whattoignore.engine.BlockDecider
import com.spiroganas.whattoignore.engine.BlockDecision
import com.spiroganas.whattoignore.engine.BlockReason
import com.spiroganas.whattoignore.testutil.FakeClock
import com.spiroganas.whattoignore.testutil.inMemoryDatabase
import com.spiroganas.whattoignore.testutil.testSettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes

@RunWith(AndroidJUnit4::class)
class ExpirySweeperTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val clock = FakeClock()
    private val notices = mutableListOf<UnblockEvent>()
    private lateinit var database: AppDatabase
    private lateinit var blockList: BlockListRepository

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        blockList = BlockListRepository(database, clock)
    }

    @After
    fun tearDown() = database.close()

    private fun TestScope.settings() = SettingsRepository(testSettingsStore(folder.root, backgroundScope), clock)

    @Test
    fun `nothing due does nothing`() =
        runTest {
            val sweeper = ExpirySweeper(blockList, settings(), clock, notices::add)
            blockList.addSite("reddit.com")
            assertEquals(emptyList<UnblockEvent>(), sweeper.sweep())
            assertTrue(notices.isEmpty())
        }

    @Test
    fun `due changes are applied and announced once`() =
        runTest {
            val settings = settings()
            val sweeper = ExpirySweeper(blockList, settings, clock, notices::add)
            blockList.addSite("reddit.com")
            blockList.addSite("youtube.com")
            blockList.addApps(listOf(AppChoice("com.game", "Game")))
            blockList.requestSiteRemoval("reddit.com")
            blockList.requestAppRemoval("com.game")
            settings.requestLoosen(DelayedSetting.BLOCKING)
            settings.requestLoosen(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS)
            clock.advanceBy(10.minutes)
            blockList.requestSiteRemoval("youtube.com")

            clock.advanceBy(DelayPolicy.LOOSEN_DELAY)
            val expected =
                listOf(
                    UnblockEvent.SiteUnblocked("reddit.com"),
                    UnblockEvent.SiteUnblocked("youtube.com"),
                    UnblockEvent.AppUnblocked("Game"),
                    UnblockEvent.BlockingPaused,
                    UnblockEvent.UnsupportedBrowsersAllowed,
                )
            assertEquals(expected, sweeper.sweep())
            assertEquals(expected, notices)
            assertEquals(emptyList<UnblockEvent>(), sweeper.sweep())
            assertEquals(expected, notices)
            assertTrue(blockList.sites.first().isEmpty())
        }

    /** Phase 1 exit criterion: removal, two hours later, notice, and the checker says "not blocked". */
    @Test
    fun `entry disappears two hours after removal and is no longer blocked`() =
        runTest {
            val settings = settings()
            val snapshots = RuleSnapshotProvider(blockList, settings, backgroundScope)
            val sweeper = ExpirySweeper(blockList, settings, clock, notices::add)
            blockList.addSite("reddit.com")
            blockList.requestSiteRemoval("reddit.com")

            val pending = snapshots.snapshot.first { s -> s.sites.any { it.removalEffectiveAt != null } }
            val blocked = BlockDecider.decideForUrlBar(pending, clock.now(), "https://reddit.com/")
            assertEquals(BlockReason.LISTED_SITE, (blocked as BlockDecision.Block).reason)

            clock.advanceBy(DelayPolicy.LOOSEN_DELAY)
            // Lazy expiry: not blocked any more even before the sweep runs.
            assertEquals(
                BlockDecision.Allow(AllowReason.NOT_LISTED),
                BlockDecider.decideForUrlBar(pending, clock.now(), "https://reddit.com/"),
            )

            sweeper.sweep()
            assertEquals(listOf(UnblockEvent.SiteUnblocked("reddit.com")), notices)
            val after = snapshots.snapshot.first { it.sites.isEmpty() }
            assertEquals(
                BlockDecision.Allow(AllowReason.NOT_LISTED),
                BlockDecider.decideForUrlBar(after, clock.now(), "https://reddit.com/"),
            )
        }
}
