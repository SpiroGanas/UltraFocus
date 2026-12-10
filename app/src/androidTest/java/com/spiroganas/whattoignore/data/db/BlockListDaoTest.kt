package com.spiroganas.whattoignore.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** DAO checks on the device's real SQLite. */
@RunWith(AndroidJUnit4::class)
class BlockListDaoTest {
    private lateinit var database: AppDatabase
    private lateinit var dao: BlockListDao

    @Before
    fun setUp() {
        database =
            Room
                .inMemoryDatabaseBuilder(
                    InstrumentationRegistry.getInstrumentation().targetContext,
                    AppDatabase::class.java,
                ).build()
        dao = database.blockListDao()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun sitesRoundTripAndExpire() =
        runTest {
            dao.insertSite(BlockedSiteEntity(domain = "reddit.com", createdAt = 1L))
            dao.insertSite(BlockedSiteEntity(domain = "a.com", createdAt = 2L))
            assertEquals(listOf("a.com", "reddit.com"), dao.observeSites().first().map { it.domain })
            dao.setSiteRemoval("reddit.com", requestedAt = 10L, effectiveAt = 20L)
            assertEquals(emptyList<BlockedSiteEntity>(), dao.dueSites(19L))
            assertEquals(listOf("reddit.com"), dao.dueSites(20L).map { it.domain })
            dao.deleteSite("reddit.com")
            assertNull(dao.findSite("reddit.com"))
        }

    @Test
    fun appsRoundTripAndExpire() =
        runTest {
            dao.insertApp(BlockedAppEntity(packageName = "com.b", label = "beta", createdAt = 1L))
            dao.insertApp(BlockedAppEntity(packageName = "com.a", label = "Alpha", createdAt = 1L))
            assertEquals(listOf("Alpha", "beta"), dao.apps().map { it.label })
            dao.setAppRemoval("com.a", requestedAt = 5L, effectiveAt = 6L)
            assertEquals(listOf("com.a"), dao.dueApps(6L).map { it.packageName })
            dao.deleteApp("com.a")
            assertEquals(listOf("com.b"), dao.observeApps().first().map { it.packageName })
        }
}
