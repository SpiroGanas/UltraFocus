package com.spiroganas.whattoignore.data.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Scaffold for schema migrations. Every exported schema version must open and
 * validate; when version 2 arrives, add a test that creates version 1, fills
 * it, migrates with [AppDatabase.MIGRATIONS] and checks the data.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, AppDatabase::class.java)

    @Test
    fun currentSchemaValidates() {
        helper.createDatabase(TEST_DB, 1).close()
        helper.runMigrationsAndValidate(TEST_DB, 1, true, *AppDatabase.MIGRATIONS).close()
    }

    @Test
    fun roomOpensTheMigratedDatabase() =
        runTest {
            helper.createDatabase(TEST_DB, 1).close()
            val database =
                Room
                    .databaseBuilder(instrumentation.targetContext, AppDatabase::class.java, TEST_DB)
                    .addMigrations(*AppDatabase.MIGRATIONS)
                    .build()
            assertTrue(database.blockListDao().sites().isEmpty())
            database.close()
        }

    private companion object {
        const val TEST_DB = "migration-test.db"
    }
}
