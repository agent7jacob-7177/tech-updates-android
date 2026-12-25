package com.code7.techupdates.data

import com.code7.techupdates.data.local.HiddenSiteDao
import com.code7.techupdates.data.local.HiddenSiteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [HiddenSites] on the `hidden_sites` table. */
internal class RoomHiddenSites(
    private val dao: HiddenSiteDao,
    private val nowEpochSec: () -> Long,
) : HiddenSites {
    override val hidden: Flow<List<String>> = dao.observeAll().map { rows -> rows.map { it.domain } }

    override suspend fun hide(domain: String) {
        val name = normalise(domain)
        if (name.isNotEmpty()) dao.upsert(HiddenSiteEntity(name, nowEpochSec()))
    }

    override suspend fun show(domain: String) = dao.delete(normalise(domain))

    private fun normalise(domain: String) = domain.trim().lowercase().removePrefix("www.")
}
