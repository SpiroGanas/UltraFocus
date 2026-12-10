package com.spiroganas.whattoignore.data

import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.core.DelayedToggle
import com.spiroganas.whattoignore.testutil.FakeClock
import com.spiroganas.whattoignore.testutil.testSettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.time.Duration.Companion.minutes

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val clock = FakeClock()
    private val delay = DelayPolicy.LOOSEN_DELAY.inWholeMilliseconds

    private fun TestScope.repository() = SettingsRepository(testSettingsStore(folder.root, backgroundScope), clock)

    @Test
    fun `defaults are strict`() =
        runTest {
            val settings = repository().settings.first()
            assertEquals(StoredSettings(), settings)
            assertEquals(DelayedToggle.ON, settings.blocking)
            assertEquals(DelayedToggle.ON, settings.blockUnsupportedBrowsers)
            assertFalse(settings.onboardingCompleted)
        }

    @Test
    fun `loosening starts a countdown that repeating does not restart`() =
        runTest {
            val repository = repository()
            repository.requestLoosen(DelayedSetting.BLOCKING)
            val deadline = clock.time + delay
            assertEquals(DelayedToggle(true, deadline), repository.settings.first().blocking)
            clock.advanceBy(20.minutes)
            repository.requestLoosen(DelayedSetting.BLOCKING)
            assertEquals(DelayedToggle(true, deadline), repository.settings.first().blocking)
        }

    @Test
    fun `cancel returns to strict`() =
        runTest {
            val repository = repository()
            repository.requestLoosen(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS)
            repository.cancelLoosen(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS)
            assertEquals(DelayedToggle.ON, repository.settings.first().blockUnsupportedBrowsers)
        }

    @Test
    fun `sweep turns a setting off at its deadline and is idempotent`() =
        runTest {
            val repository = repository()
            repository.requestLoosen(DelayedSetting.BLOCKING)
            assertEquals(emptyList<DelayedSetting>(), repository.sweep(clock.time + delay - 1))
            assertEquals(listOf(DelayedSetting.BLOCKING), repository.sweep(clock.time + delay))
            assertEquals(DelayedToggle.OFF, repository.settings.first().blocking)
            assertEquals(emptyList<DelayedSetting>(), repository.sweep(clock.time + delay))
        }

    @Test
    fun `both settings can expire in one sweep`() =
        runTest {
            val repository = repository()
            repository.requestLoosen(DelayedSetting.BLOCKING)
            repository.requestLoosen(DelayedSetting.BLOCK_UNSUPPORTED_BROWSERS)
            assertEquals(DelayedSetting.entries.toList(), repository.sweep(clock.time + delay))
        }

    @Test
    fun `tightening is immediate from off and while pending`() =
        runTest {
            val repository = repository()
            repository.requestLoosen(DelayedSetting.BLOCKING)
            repository.sweep(clock.time + delay)
            repository.tighten(DelayedSetting.BLOCKING)
            assertEquals(DelayedToggle.ON, repository.settings.first().blocking)
            repository.requestLoosen(DelayedSetting.BLOCKING)
            repository.tighten(DelayedSetting.BLOCKING)
            assertEquals(DelayedToggle.ON, repository.settings.first().blocking)
        }

    @Test
    fun `loosening an off setting does nothing`() =
        runTest {
            val repository = repository()
            repository.requestLoosen(DelayedSetting.BLOCKING)
            repository.sweep(clock.time + delay)
            clock.advanceBy(DelayPolicy.LOOSEN_DELAY * 3)
            repository.requestLoosen(DelayedSetting.BLOCKING)
            assertEquals(DelayedToggle.OFF, repository.settings.first().blocking)
        }

    @Test
    fun `settings survive a new store on the same file`() =
        runTest {
            // DataStore allows one active store per file, so close the first one before reopening.
            val firstJob = Job()
            val firstScope = CoroutineScope(backgroundScope.coroutineContext + firstJob)
            SettingsRepository(testSettingsStore(folder.root, firstScope), clock).requestLoosen(DelayedSetting.BLOCKING)
            firstJob.cancelAndJoin()
            val reread = testSettingsStore(folder.root, backgroundScope).settings.first()
            assertTrue(reread.blocking.isPendingOffAt(clock.time))
        }

    @Test
    fun `onboarding flag is stored`() =
        runTest {
            val repository = repository()
            repository.setOnboardingCompleted(true)
            assertTrue(repository.settings.first().onboardingCompleted)
        }
}
