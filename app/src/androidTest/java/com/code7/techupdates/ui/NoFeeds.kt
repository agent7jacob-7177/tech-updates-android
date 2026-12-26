package com.code7.techupdates.ui

import com.code7.techupdates.data.remote.FeedFailure
import com.code7.techupdates.data.remote.FeedFetcher
import com.code7.techupdates.data.remote.FeedResponse
import com.code7.techupdates.data.remote.FeedValidators

/** No website answers: two are followed by default, and their live posts must not reach a test or a picture. */
internal object NoFeeds : FeedFetcher {
    override suspend fun fetch(
        url: String,
        validators: FeedValidators,
    ): FeedResponse = FeedResponse.Failed(FeedFailure.HTTP_STATUS, HTTP_NOT_FOUND)

    private const val HTTP_NOT_FOUND = 404
}
