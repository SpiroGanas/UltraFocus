package com.spiroganas.whattoignore.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class SettingsStoreTest {
    private class FailingDataStore(
        private val error: Throwable,
    ) : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw error }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = throw error
    }

    @Test
    fun `read errors fall back to the strict defaults`() =
        runTest {
            assertEquals(StoredSettings(), SettingsStore(FailingDataStore(IOException("disk"))).settings.first())
        }

    @Test(expected = IllegalStateException::class)
    fun `other errors are not swallowed`() =
        runTest {
            SettingsStore(FailingDataStore(IllegalStateException("bug"))).settings.first()
            Unit
        }
}
