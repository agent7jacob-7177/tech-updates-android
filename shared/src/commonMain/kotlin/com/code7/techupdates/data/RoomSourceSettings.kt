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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** [SourceSettings] on the `sources` table. Every change reads and writes its row in one transaction. */
internal class RoomSourceSettings(
    private val database: AppDatabase,
    private val nowEpochSec: () -> Long,
) : SourceSettings {
    private val dao = database.sourceDao()
    private val catalogue = listOf(Source.HackerNews) + StarterSources.all

    override val sources: Flow<List<Source>> = dao.observeAll().map(::sourcesOf).distinctUntilChanged()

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
        val row = dao.get(sourceId) ?: catalogue.firstOrNull { it.id == sourceId }?.toRow()
        if (row != null) dao.upsert(row.copy(enabled = enabled))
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
            if (customRow(sourceId) != null) {
                dao.delete(sourceId)
                database.feedItemDao().deleteForSource(sourceId)
            }
        }

    /** The sources as they are now. */
    suspend fun current(): List<Source> = sources.first()

    private suspend fun customRow(sourceId: String): SourceEntity? =
        dao.get(sourceId)?.takeIf { it.kind == SourceKind.CUSTOM.name }

    private fun sourcesOf(rows: List<SourceEntity>): List<Source> {
        val byId = rows.associateBy { it.id }
        val bundled = catalogue.map { it.copy(enabled = byId[it.id]?.enabled ?: it.enabled) }
        val added =
            rows
                .filter { it.kind == SourceKind.CUSTOM.name }
                .map { Source(it.id, it.name, it.siteUrl, it.feedUrl, SourceKind.CUSTOM, it.enabled) }
        return bundled + added
    }

    private fun Source.toRow() = SourceEntity(id, name, siteUrl, feedUrl, kind.name, enabled, addedAt = nowEpochSec())
}
