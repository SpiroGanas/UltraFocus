package com.spiroganas.whattoignore.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockListDao {
    @Query("SELECT * FROM blocked_site ORDER BY domain")
    fun observeSites(): Flow<List<BlockedSiteEntity>>

    @Query("SELECT * FROM blocked_site ORDER BY domain")
    suspend fun sites(): List<BlockedSiteEntity>

    @Query("SELECT * FROM blocked_site WHERE domain = :domain")
    suspend fun findSite(domain: String): BlockedSiteEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSite(site: BlockedSiteEntity): Long

    @Query(
        "UPDATE blocked_site SET removal_requested_at = :requestedAt, removal_effective_at = :effectiveAt " +
            "WHERE domain = :domain",
    )
    suspend fun setSiteRemoval(
        domain: String,
        requestedAt: Long?,
        effectiveAt: Long?,
    ): Int

    @Query("DELETE FROM blocked_site WHERE domain = :domain")
    suspend fun deleteSite(domain: String): Int

    @Query("SELECT * FROM blocked_site WHERE removal_effective_at IS NOT NULL AND removal_effective_at <= :now")
    suspend fun dueSites(now: Long): List<BlockedSiteEntity>

    @Query("SELECT * FROM blocked_app ORDER BY label COLLATE NOCASE")
    fun observeApps(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_app ORDER BY label COLLATE NOCASE")
    suspend fun apps(): List<BlockedAppEntity>

    @Query("SELECT * FROM blocked_app WHERE package_name = :packageName")
    suspend fun findApp(packageName: String): BlockedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApp(app: BlockedAppEntity)

    @Query(
        "UPDATE blocked_app SET removal_requested_at = :requestedAt, removal_effective_at = :effectiveAt " +
            "WHERE package_name = :packageName",
    )
    suspend fun setAppRemoval(
        packageName: String,
        requestedAt: Long?,
        effectiveAt: Long?,
    ): Int

    @Query("DELETE FROM blocked_app WHERE package_name = :packageName")
    suspend fun deleteApp(packageName: String): Int

    @Query("SELECT * FROM blocked_app WHERE removal_effective_at IS NOT NULL AND removal_effective_at <= :now")
    suspend fun dueApps(now: Long): List<BlockedAppEntity>
}
