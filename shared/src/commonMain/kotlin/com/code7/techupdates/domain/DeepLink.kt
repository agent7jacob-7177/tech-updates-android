package com.code7.techupdates.domain

/** The web app's reader links: `https://agent7jacob-7177.github.io/code7/#story/<id>`. */
object DeepLink {
    const val HOST = "agent7jacob-7177.github.io"
    private val PATHS = setOf("/code7", "/code7/", "/code7/index.html")

    /** JS `route()`: `location.hash.match(/^#story\/(\d+)$/)`. */
    private val STORY_FRAGMENT = Regex("""^story/(\d+)$""")

    /**
     * The story id of a web reader link, or null if [uri] is not one (other site pages, other
     * fragments, malformed input). Android intent filters cannot match on the fragment, so this is
     * where `#story/<id>` is told apart from plain links to the web app.
     */
    fun storyId(uri: String?): String? {
        val parsed =
            uri
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let { runCatching { UriRef.parse(it) }.getOrNull() }
                ?.takeIf {
                    it.scheme.equals("https", ignoreCase = true) &&
                        it.server?.host.equals(HOST, ignoreCase = true) &&
                        it.path in PATHS
                }
        return parsed?.fragment?.let { STORY_FRAGMENT.matchEntire(it)?.groupValues?.get(1) }
    }

    /** The web reader link for [storyId] (inverse of [storyId]); "" for a story that is not from Hacker News. */
    fun storyUrl(storyId: String): String = if (isHackerNews(storyId)) "https://$HOST/code7/#story/$storyId" else ""
}
