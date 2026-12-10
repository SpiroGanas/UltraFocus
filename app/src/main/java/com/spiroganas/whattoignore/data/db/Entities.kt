package com.spiroganas.whattoignore.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.spiroganas.whattoignore.core.ListRule

@Entity(tableName = "blocked_site", indices = [Index(value = ["domain"], unique = true)])
data class BlockedSiteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "removal_requested_at") val removalRequestedAt: Long? = null,
    @ColumnInfo(name = "removal_effective_at") val removalEffectiveAt: Long? = null,
) {
    fun toRule(): ListRule = ListRule(key = domain, label = domain, removalEffectiveAt = removalEffectiveAt)
}

@Entity(tableName = "blocked_app")
data class BlockedAppEntity(
    @PrimaryKey @ColumnInfo(name = "package_name") val packageName: String,
    val label: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "removal_requested_at") val removalRequestedAt: Long? = null,
    @ColumnInfo(name = "removal_effective_at") val removalEffectiveAt: Long? = null,
) {
    fun toRule(): ListRule = ListRule(key = packageName, label = label, removalEffectiveAt = removalEffectiveAt)
}
