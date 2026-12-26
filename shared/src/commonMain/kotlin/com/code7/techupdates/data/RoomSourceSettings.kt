package com.code7.techupdates.data

import com.code7.techupdates.data.local.AppDatabase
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
                    dao.upsert(added.toRow())
                    AddSourceResult.ADDED
                }
            }
        }

    override suspend fun rename(
        sourceId: String,
        name: String,
    ) = database.inTransaction {
        val row = customRow(sourceId)
        if (row != null && name.isNotBlank()) dao.upsert(row.copy(name = cappedName(name.trim()).trim()))
    }

    override suspend fun remove(sourceId: String) =
        database.inTransaction {
            val row = rowOf(sourceId) ?: return@inTransaction
            if (row.kind == SourceKind.CUSTOM.name) {
                dao.delete(sourceId)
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

    /** The stored row, or for a bundled source without one the row that says the same as none. */
    private suspend fun rowOf(sourceId: String): SourceEntity? =
        dao.get(sourceId)
            ?: catalogue.firstOrNull { it.id == sourceId }?.let { it.toRow().copy(removed = it.removedWithoutRow) }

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

    private suspend fun customRow(sourceId: String): SourceEntity? =
        dao.get(sourceId)?.takeIf { it.kind == SourceKind.CUSTOM.name }

    private fun Source.toRow() =
        SourceEntity(
            id,
            name,
            siteUrl,
            feedUrl,
            kind.name,
            enabled,
            addedAt = nowEpochSec(),
            readsInApp = readsInApp,
        )
}

private val catalogue = listOf(Source.HackerNews) + StarterSources.all

/** Without a row Hacker News is followed and a starter only suggested. */
private val Source.removedWithoutRow: Boolean get() = kind == SourceKind.STARTER

private fun sourcesOf(rows: List<SourceEntity>): List<Source> {
    val byId = rows.associateBy { it.id }
    val bundled =
        catalogue.map {
            val row = byId[it.id]
            it.copy(enabled = row?.enabled ?: it.enabled, readsInApp = row?.readsInApp)
        }
    val added =
        rows
            .filter { it.kind == SourceKind.CUSTOM.name }
            .map { Source(it.id, it.name, it.siteUrl, it.feedUrl, SourceKind.CUSTOM, it.enabled, it.readsInApp) }
    return bundled + added
}
