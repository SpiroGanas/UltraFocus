package com.spiroganas.whattoignore.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.core.DomainError
import com.spiroganas.whattoignore.data.db.AppDatabase
import com.spiroganas.whattoignore.testutil.FakeClock
import com.spiroganas.whattoignore.testutil.inMemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.minutes

@RunWith(AndroidJUnit4::class)
class BlockListRepositoryTest {
    private val clock = FakeClock()
    private val delay = DelayPolicy.LOOSEN_DELAY
    private lateinit var database: AppDatabase
    private lateinit var repository: BlockListRepository

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        repository = BlockListRepository(database, clock)
    }

    @After
    fun tearDown() = database.close()

    private suspend fun site(domain: String) = repository.sites.first().firstOrNull { it.domain == domain }

    private suspend fun app(packageName: String) = repository.apps.first().firstOrNull { it.packageName == packageName }

    @Test
    fun `adding a site is immediate and normalised`() =
        runTest {
            assertEquals(AddSiteResult.Added("reddit.com"), repository.addSite("https://www.Reddit.com/r/all"))
            val stored = site("reddit.com")!!
            assertEquals(clock.time, stored.createdAt)
            assertNull(stored.removalEffectiveAt)
        }

    @Test
    fun `invalid input is refused`() =
        runTest {
            assertEquals(AddSiteResult.Invalid(DomainError.SINGLE_LABEL), repository.addSite("reddit"))
            assertTrue(repository.sites.first().isEmpty())
        }

    @Test
    fun `duplicate is refused`() =
        runTest {
            repository.addSite("reddit.com")
            assertEquals(AddSiteResult.AlreadyListed("reddit.com"), repository.addSite("www.reddit.com"))
        }

    @Test
    fun `parent and subdomain may both be listed`() =
        runTest {
            repository.addSite("reddit.com")
            assertEquals(AddSiteResult.Added("old.reddit.com"), repository.addSite("old.reddit.com"))
            assertEquals(2, repository.sites.first().size)
        }

    @Test
    fun `removal starts a two hour countdown`() =
        runTest {
            repository.addSite("reddit.com")
            assertTrue(repository.requestSiteRemoval("reddit.com"))
            val stored = site("reddit.com")!!
            assertEquals(clock.time, stored.removalRequestedAt)
            assertEquals(clock.time + delay.inWholeMilliseconds, stored.removalEffectiveAt)
        }

    @Test
    fun `repeating a removal request does not restart the timer`() =
        runTest {
            repository.addSite("reddit.com")
            repository.requestSiteRemoval("reddit.com")
            val first = site("reddit.com")!!.removalEffectiveAt
            clock.advanceBy(30.minutes)
            assertFalse(repository.requestSiteRemoval("reddit.com"))
            assertEquals(first, site("reddit.com")!!.removalEffectiveAt)
        }

    @Test
    fun `removal of an unknown site does nothing`() =
        runTest {
            assertFalse(repository.requestSiteRemoval("missing.com"))
            assertFalse(repository.cancelSiteRemoval("missing.com"))
        }

    @Test
    fun `pending removal can be cancelled`() =
        runTest {
            repository.addSite("reddit.com")
            repository.requestSiteRemoval("reddit.com")
            clock.advanceBy(delay - 1.minutes)
            assertTrue(repository.cancelSiteRemoval("reddit.com"))
            assertNull(site("reddit.com")!!.removalEffectiveAt)
            assertFalse(repository.cancelSiteRemoval("reddit.com"))
        }

    @Test
    fun `adding a site pending removal cancels the removal`() =
        runTest {
            repository.addSite("reddit.com")
            repository.requestSiteRemoval("reddit.com")
            assertEquals(AddSiteResult.RemovalCancelled("reddit.com"), repository.addSite("reddit.com"))
            assertNull(site("reddit.com")!!.removalEffectiveAt)
        }

    @Test
    fun `sweep removes a site exactly at its deadline and is idempotent`() =
        runTest {
            repository.addSite("reddit.com")
            repository.requestSiteRemoval("reddit.com")
            val deadline = clock.time + delay.inWholeMilliseconds
            assertEquals(SweptEntries(emptyList(), emptyList()), repository.sweep(deadline - 1))
            assertEquals(SweptEntries(listOf("reddit.com"), emptyList()), repository.sweep(deadline))
            assertNull(site("reddit.com"))
            assertEquals(SweptEntries(emptyList(), emptyList()), repository.sweep(deadline))
        }

    @Test
    fun `several pending sites expire at their own deadlines`() =
        runTest {
            repository.addSite("a.com")
            repository.addSite("b.com")
            repository.requestSiteRemoval("a.com")
            clock.advanceBy(30.minutes)
            repository.requestSiteRemoval("b.com")
            clock.advanceBy(delay - 30.minutes)
            assertEquals(listOf("a.com"), repository.sweep(clock.time).domains)
            assertEquals(emptyList<String>(), repository.sweep(clock.time).domains)
            clock.advanceBy(30.minutes)
            assertEquals(listOf("b.com"), repository.sweep(clock.time).domains)
        }

    @Test
    fun `a site whose removal took effect but was not swept behaves as absent`() =
        runTest {
            repository.addSite("reddit.com")
            repository.requestSiteRemoval("reddit.com")
            clock.advanceBy(delay)
            assertFalse(repository.requestSiteRemoval("reddit.com"))
            assertFalse(repository.cancelSiteRemoval("reddit.com"))
            assertEquals(AddSiteResult.Added("reddit.com"), repository.addSite("reddit.com"))
            val stored = site("reddit.com")!!
            assertNull(stored.removalEffectiveAt)
            assertEquals(clock.time, stored.createdAt)
        }

    @Test
    fun `adding apps is immediate and skips apps already blocked`() =
        runTest {
            val choices = listOf(AppChoice("com.game", "Game"), AppChoice("com.chat", "Chat"))
            assertEquals(2, repository.addApps(choices))
            assertEquals(0, repository.addApps(choices))
            assertEquals(listOf("Chat", "Game"), repository.apps.first().map { it.label })
        }

    @Test
    fun `app removal follows the same rules`() =
        runTest {
            repository.addApps(listOf(AppChoice("com.game", "Game")))
            assertTrue(repository.requestAppRemoval("com.game"))
            val effective = app("com.game")!!.removalEffectiveAt
            assertEquals(clock.time + delay.inWholeMilliseconds, effective)
            clock.advanceBy(10.minutes)
            assertFalse(repository.requestAppRemoval("com.game"))
            assertEquals(effective, app("com.game")!!.removalEffectiveAt)
            assertTrue(repository.cancelAppRemoval("com.game"))
            assertFalse(repository.cancelAppRemoval("com.game"))
            assertFalse(repository.requestAppRemoval("com.missing"))
            assertFalse(repository.cancelAppRemoval("com.missing"))
        }

    @Test
    fun `re-adding an app pending removal cancels the removal`() =
        runTest {
            repository.addApps(listOf(AppChoice("com.game", "Game")))
            repository.requestAppRemoval("com.game")
            assertEquals(1, repository.addApps(listOf(AppChoice("com.game", "Game"))))
            assertNull(app("com.game")!!.removalEffectiveAt)
        }

    @Test
    fun `app removal is swept and an expired app can be re-added`() =
        runTest {
            repository.addApps(listOf(AppChoice("com.game", "Game"), AppChoice("com.chat", "Chat")))
            repository.requestAppRemoval("com.game")
            repository.requestAppRemoval("com.chat")
            clock.advanceBy(delay)
            assertEquals(1, repository.addApps(listOf(AppChoice("com.chat", "Chat"))))
            assertNull(app("com.chat")!!.removalEffectiveAt)
            assertEquals(SweptEntries(emptyList(), listOf("Game")), repository.sweep(clock.time))
            assertNull(app("com.game"))
        }
}
