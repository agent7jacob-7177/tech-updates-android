package com.code7.techupdates.ui.sources

import com.code7.techupdates.data.SiteCheck
import com.code7.techupdates.data.SiteCheckResult
import kotlinx.coroutines.CompletableDeferred

/** A "Check again" that answers when the test says so. */
class StubSiteCheck : SiteCheck {
    val asked = mutableListOf<String>()
    private var pending = CompletableDeferred<SiteCheckResult>()

    fun answer(result: SiteCheckResult) {
        val open = pending
        pending = CompletableDeferred()
        open.complete(result)
    }

    override suspend fun check(storyUrls: List<String>) = SiteCheckResult.UNKNOWN

    override suspend fun recheck(sourceId: String): SiteCheckResult {
        asked += sourceId
        return pending.await()
    }
}
