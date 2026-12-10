package com.spiroganas.whattoignore.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.core.DelayedToggle
import com.spiroganas.whattoignore.core.ListRule
import com.spiroganas.whattoignore.data.db.AppDatabase
import com.spiroganas.whattoignore.testutil.FakeClock
import com.spiroganas.whattoignore.testutil.inMemoryDatabase
import com.spiroganas.whattoignore.testutil.testSettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RuleSnapshotProviderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val clock = FakeClock()
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        database = inMemoryDatabase()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun `snapshot reflects lists and settings`() =
        runTest {
            val blockList = BlockListRepository(database, clock)
            val settings = SettingsRepository(testSettingsStore(folder.root, backgroundScope), clock)
            val provider = RuleSnapshotProvider(blockList, settings, backgroundScope)

            val initial = provider.current()
            assertTrue(initial.loaded)
            assertTrue(initial.sites.isEmpty())

            blockList.addSite("reddit.com")
            blockList.addApps(listOf(AppChoice("com.game", "Game")))
            settings.requestLoosen(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS)

            val updated =
                provider.snapshot.first {
                    it.sites.isNotEmpty() && it.apps.isNotEmpty() && it.blockUnsupportedBrowsers.offEffectiveAt != null
                }
            assertEquals(listOf(ListRule("reddit.com")), updated.sites)
            assertEquals(listOf(ListRule("com.game", "Game")), updated.apps)
            assertEquals(DelayedToggle.ON, updated.blocking)
            assertEquals(updated.blockUnsupportedBrowsers.offEffectiveAt, updated.nextDeadline())
        }
}
