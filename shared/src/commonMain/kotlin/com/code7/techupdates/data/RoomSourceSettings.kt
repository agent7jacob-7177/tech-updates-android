package com.code7.techupdates.data

import com.code7.techupdates.data.local.AppDatabase
import com.code7.techupdates.data.local.SourceDao
import com.code7.techupdates.data.local.SourceEntity
import com.code7.techupdates.data.local.inTransaction
import com.code7.techupdates.domain.Source
import com.code7.techupdates.domain.SourceKind
import com.code7.techupdates.domain.StarterSources
import com.code7.techupdates.domain.cappedName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** [SourceSettings] on the `sources` table. Every change reads and writes its row in one transaction. */
internal class RoomSourceSettings(
    private val database: AppDatabase,
    private val nowEpochSec: () -> Long,
) : SourceSettings {
    private val dao = database.sourceDao()

    override val sources: Flow<List<Source>> = dao.observeAll().map(::sourcesOf).distinctUntilChanged()

    override val followed: Flow<List<Source>> = bySubscription(followed = true)

    override val suggested: Flow<List<Source>> = bySubscription(followed = false)

    override val statuses: Flow<Map<String, SourceStatus>> =
        dao
            .observeAll()
            .map { rows ->
                rows
                    .filter { it.lastAttemptAt != null }
                    .associate {
                        it.id to SourceStatus(it.lastSuccessAt, failing = it.lastAttemptAt != it.lastSuccessAt)
                    }
            }.distinctUntilChanged()

    override suspend fun setEnabled(
        sourceId: String,
        enabled: Boolean,
    ) = database.inTransaction {
        val row = rowOf(sourceId)
        if (row != null && (enabled || !row.removed)) dao.upsert(row.copy(enabled = enabled, removed = false))
    }

    override suspend fun restore(sourceId: String) =
        database.inTransaction {
            val row = rowOf(sourceId)
            if (row != null && row.removed) dao.upsert(row.copy(enabled = true, removed = false))
        }

    override suspend fun setReadsInApp(
        sourceId: String,
        readsInApp: Boolean?,
    ) = database.inTransaction {
        val row = rowOf(sourceId)
        if (row != null) dao.upsert(row.copy(readsInApp = readsInApp))
    }

    override suspend fun add(source: Source): AddSourceResult =
        database.inTransaction {
            val all = sourcesOf(dao.all())
            when {
                all.any { it.id == source.id || it.feedUrl == source.feedUrl } -> {
                    AddSourceResult.ALREADY_ADDED
                }

                all.count { it.kind == SourceKind.CUSTOM } >= SourceSettings.MAX_CUSTOM -> {
                    AddSourceResult.LIMIT_REACHED
                }

                else -> {
                    val added = source.copy(name = cappedName(source.name), kind = SourceKind.CUSTOM, enabled = true)
                    dao.upsert(added.toRow(nowEpochSec()))
                    AddSourceResult.ADDED
                }
            }
        }

    override suspend fun rename(
        sourceId: String,
        name: String,
    ) = database.inTransaction {
        val row = dao.get(sourceId)?.takeIf { it.kind == SourceKind.CUSTOM.name }
        if (row != null && name.isNotBlank()) dao.upsert(row.copy(name = cappedName(name.trim()).trim()))
    }

    override suspend fun remove(sourceId: String) =
        database.inTransaction {
            val row = rowOf(sourceId) ?: return@inTransaction
            if (row.kind == SourceKind.CUSTOM.name) {
                dao.delete(sourceId)
                dao.removeBundledTwin(row.feedUrl, nowEpochSec())
            } else {
                // The row stays to say so. A `Retry-After` still counts if the source is restored.
                dao.upsert(
                    row.copy(
                        enabled = false,
                        removed = true,
                        etag = null,
                        lastModified = null,
                        lastAttemptAt = null,
                        lastSuccessAt = null,
                    ),
                )
            }
            database.feedItemDao().deleteForSource(sourceId)
        }

    /**
     * The row of [sourceId], stored first if a bundled source has none yet: a fetch keeps its times and
     * `Retry-After` there. Null for an unknown id.
     */
    suspend fun storedRow(sourceId: String): SourceEntity? =
        database.inTransaction {
            dao.get(sourceId) ?: rowOf(sourceId)?.also { dao.upsert(it) }
        }

    /** The stored row, or for a bundled source without one the row that says the same as none. */
    private suspend fun rowOf(sourceId: String): SourceEntity? =
        dao.get(sourceId)
            ?: catalogue.firstOrNull { it.id == sourceId }?.let {
                it
                    .toRow(
                        nowEpochSec(),
                    ).copy(removed = it.removedWithoutRow)
            }

    private fun bySubscription(followed: Boolean): Flow<List<Source>> =
        dao
            .observeAll()
            .map { rows ->
                val byId = rows.associateBy { it.id }
                sourcesOf(rows).filter { source ->
                    val removed = byId[source.id]?.removed ?: source.removedWithoutRow
                    removed != followed
                }
            }.distinctUntilChanged()
}

private fun Source.toRow(addedAt: Long) =
    SourceEntity(id, name, siteUrl, feedUrl, kind.name, enabled, addedAt = addedAt, readsInApp = readsInApp)

/**
 * The user had added a followed-by-default site themselves, which stood in for the bundled one. Removing it must
 * not bring the bundled one up.
 */
private suspend fun SourceDao.removeBundledTwin(
    feedUrl: String,
    now: Long,
) {
    val twin = StarterSources.makers.firstOrNull { addressKey(it.feedUrl) == addressKey(feedUrl) } ?: return
    if (get(twin.id) == null) upsert(twin.toRow(now).copy(enabled = false, removed = true))
}

private val catalogue = listOf(Source.HackerNews) + StarterSources.makers + StarterSources.all

/** Without a row a source that is on by default is followed, and any other starter only suggested. */
private val Source.removedWithoutRow: Boolean get() = kind == SourceKind.STARTER && !enabled

private fun sourcesOf(rows: List<SourceEntity>): List<Source> {
    val byId = rows.associateBy { it.id }
    val own = rows.filter { it.kind == SourceKind.CUSTOM.name }.map { addressKey(it.feedUrl) }.toSet()
    val bundled =
        catalogue.mapNotNull {
            val row = byId[it.id]
            // A site the user added themselves is not listed, or switched on, a second time.
            if (row == null && it in StarterSources.makers && addressKey(it.feedUrl) in own) return@mapNotNull null
            it.copy(enabled = row?.enabled ?: it.enabled, readsInApp = row?.readsInApp)
        }
    val added =
        rows
            .filter { it.kind == SourceKind.CUSTOM.name }
            .map { Source(it.id, it.name, it.siteUrl, it.feedUrl, SourceKind.CUSTOM, it.enabled, it.readsInApp) }
    return bundled + added
}
