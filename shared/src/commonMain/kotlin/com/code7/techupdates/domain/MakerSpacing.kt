package com.code7.techupdates.domain

/**
 * The maker's blogs ([StarterSources.makers]) stand lower in Top, This week and For you, so that a new install does
 * not look like self-promotion: the k-th of their stories, both blogs counted together, stands at place 5k or later
 * (places 5, 10, 15 ...) while another source has a story to list. Another source's story takes the skipped place;
 * once the others have run out, theirs follow. It is by source id, whatever was learned: a blog the user added as
 * their own website is an ordinary source.
 */
object MakerSpacing {
    private const val EVERY = 5
    private val ids = StarterSources.makers.map { it.id }.toSet()

    fun isMaker(sourceId: String): Boolean = sourceId in ids

    /** Whether a maker story has to wait, with [listed] places taken, [makersListed] of them by the makers. */
    fun holds(
        listed: Int,
        makersListed: Int,
    ): Boolean = listed + 1 < EVERY * (makersListed + 1)
}
