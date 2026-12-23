package com.code7.techupdates.domain

/** `![alt](url "title")`, alone or wrapped in a link, at the very start of the text. */
private val LeadingImage =
    Regex("""^\s*(?:\[\s*)?!\[[^\]]*]\(\s*<?([^\s)>]+)>?(?:\s+"[^"]*")?\s*\)(?:\s*]\([^)]*\))?""")

/** The picture's address without scheme, query and fragment, host in lower case. */
internal fun pictureIdentity(url: String): String {
    val noFragment = url.trim().substringBefore('#').substringBefore('?')
    val noScheme = noFragment.substringAfter("://", noFragment).removePrefix("//")
    val host = noScheme.substringBefore('/')
    return host.lowercase() + noScheme.removePrefix(host)
}

/**
 * [markdown] without its first image when that image comes before any body text and is the same picture
 * as [heroUrl] (same address ignoring scheme, query and fragment), so the article page does not show it
 * twice. Every other image stays.
 */
fun dropLeadingImage(
    markdown: String,
    heroUrl: String,
): String {
    val match = LeadingImage.find(markdown)
    val isHero = match != null && pictureIdentity(match.groupValues[1]) == pictureIdentity(heroUrl)
    return if (match != null && isHero) markdown.substring(match.range.last + 1).trimStart() else markdown
}
