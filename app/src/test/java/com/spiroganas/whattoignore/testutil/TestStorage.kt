package com.spiroganas.whattoignore.testutil

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.spiroganas.whattoignore.data.SettingsStore
import com.spiroganas.whattoignore.data.db.AppDatabase
import kotlinx.coroutines.CoroutineScope
import java.io.File

/** An in-memory Room database for Robolectric tests. */
fun inMemoryDatabase(): AppDatabase =
    Room
        .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()

/** A settings store backed by a fresh file in [directory]. */
fun testSettingsStore(
    directory: File,
    scope: CoroutineScope,
): SettingsStore =
    SettingsStore(
        PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(directory, "settings.preferences_pb") },
        ),
    )
