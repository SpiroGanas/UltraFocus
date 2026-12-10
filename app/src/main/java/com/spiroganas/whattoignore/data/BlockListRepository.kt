package com.spiroganas.whattoignore.data

import androidx.room.withTransaction
import com.spiroganas.whattoignore.core.Clock
import com.spiroganas.whattoignore.core.DelayPolicy
import com.spiroganas.whattoignore.core.DomainError
import com.spiroganas.whattoignore.core.DomainNormalizer
import com.spiroganas.whattoignore.core.NormalizedDomain
import com.spiroganas.whattoignore.data.db.AppDatabase
import com.spiroganas.whattoignore.data.db.BlockedAppEntity
import com.spiroganas.whattoignore.data.db.BlockedSiteEntity
import kotlinx.coroutines.flow.Flow

/** Outcome of adding a website. */
sealed interface AddSiteResult {
    data class Added(
        val domain: String,
    ) : AddSiteResult

    data class RemovalCancelled(
        val domain: String,
    ) : AddSiteResult

    data class AlreadyListed(
        val domain: String,
    ) : AddSiteResult

    data class Invalid(
        val error: DomainError,
    ) : AddSiteResult
}

/** An app chosen in the picker. */
data class AppChoice(
    val packageName: String,
    val label: String,
)

/** Entries whose removal took effect and were deleted by [BlockListRepository.sweep]. */
data class SweptEntries(
    val domains: List<String>,
    val appLabels: List<String>,
)

/**
 * The website and app lists, following the state machine
 * absent → BLOCKED → PENDING_REMOVAL → absent, where adding is immediate and
 * removal takes [DelayPolicy.LOOSEN_DELAY] and can be cancelled.
 */
class BlockListRepository(
    private val database: AppDatabase,
    private val clock: Clock,
) {
    private val dao = database.blockListDao()

    val sites: Flow<List<BlockedSiteEntity>> = dao.observeSites()
    val apps: Flow<List<BlockedAppEntity>> = dao.observeApps()

    suspend fun addSite(input: String): AddSiteResult =
        when (val normalized = DomainNormalizer.normalize(input)) {
            is NormalizedDomain.Invalid -> AddSiteResult.Invalid(normalized.error)
            is NormalizedDomain.Valid -> addDomain(normalized.domain)
        }

    private suspend fun addDomain(domain: String): AddSiteResult =
        database.withTransaction {
            val now = clock.now()
            val existing = dao.findSite(domain)
            val rule = existing?.toRule()
            when {
                rule == null -> {
                    dao.insertSite(BlockedSiteEntity(domain = domain, createdAt = now))
                    AddSiteResult.Added(domain)
                }

                rule.isPendingRemovalAt(now) -> {
                    dao.setSiteRemoval(domain, requestedAt = null, effectiveAt = null)
                    AddSiteResult.RemovalCancelled(domain)
                }

                rule.isInForceAt(now) -> {
                    AddSiteResult.AlreadyListed(domain)
                }

                else -> {
                    // Removal took effect but the sweeper has not deleted the row yet.
                    dao.deleteSite(domain)
                    dao.insertSite(BlockedSiteEntity(domain = domain, createdAt = now))
                    AddSiteResult.Added(domain)
                }
            }
        }

    /** Starts the 2-hour countdown. Returns false if the site is not blocked or already pending. */
    suspend fun requestSiteRemoval(domain: String): Boolean =
        database.withTransaction {
            val now = clock.now()
            val rule = dao.findSite(domain)?.toRule()
            if (rule == null || !rule.isInForceAt(now) || rule.removalEffectiveAt != null) {
                false
            } else {
                dao.setSiteRemoval(domain, requestedAt = now, effectiveAt = DelayPolicy.effectiveAt(now)) > 0
            }
        }

    /** Cancels a pending removal. Returns false if nothing was pending. */
    suspend fun cancelSiteRemoval(domain: String): Boolean =
        database.withTransaction {
            val rule = dao.findSite(domain)?.toRule()
            if (rule == null || !rule.isPendingRemovalAt(clock.now())) {
                false
            } else {
                dao.setSiteRemoval(domain, requestedAt = null, effectiveAt = null) > 0
            }
        }

    /**
     * Blocks the chosen apps immediately. An app pending removal has its removal
     * cancelled. Returns the number of apps that are newly blocked or un-pended.
     */
    suspend fun addApps(choices: List<AppChoice>): Int =
        database.withTransaction {
            val now = clock.now()
            choices.count { choice ->
                val rule = dao.findApp(choice.packageName)?.toRule()
                when {
                    rule != null && rule.isPendingRemovalAt(now) -> {
                        dao.setAppRemoval(choice.packageName, requestedAt = null, effectiveAt = null)
                        true
                    }

                    rule != null && rule.isInForceAt(now) -> {
                        false
                    }

                    else -> {
                        dao.insertApp(
                            BlockedAppEntity(packageName = choice.packageName, label = choice.label, createdAt = now),
                        )
                        true
                    }
                }
            }
        }

    suspend fun requestAppRemoval(packageName: String): Boolean =
        database.withTransaction {
            val now = clock.now()
            val rule = dao.findApp(packageName)?.toRule()
            if (rule == null || !rule.isInForceAt(now) || rule.removalEffectiveAt != null) {
                false
            } else {
                dao.setAppRemoval(packageName, requestedAt = now, effectiveAt = DelayPolicy.effectiveAt(now)) > 0
            }
        }

    suspend fun cancelAppRemoval(packageName: String): Boolean =
        database.withTransaction {
            val rule = dao.findApp(packageName)?.toRule()
            if (rule == null || !rule.isPendingRemovalAt(clock.now())) {
                false
            } else {
                dao.setAppRemoval(packageName, requestedAt = null, effectiveAt = null) > 0
            }
        }

    /** Deletes every entry whose removal time is at or before [now]. Idempotent. */
    suspend fun sweep(now: Long): SweptEntries =
        database.withTransaction {
            val sites = dao.dueSites(now)
            val apps = dao.dueApps(now)
            sites.forEach { dao.deleteSite(it.domain) }
            apps.forEach { dao.deleteApp(it.packageName) }
            SweptEntries(domains = sites.map { it.domain }, appLabels = apps.map { it.label })
        }
}
