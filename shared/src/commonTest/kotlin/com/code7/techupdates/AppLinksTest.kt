package com.code7.techupdates

import kotlin.test.Test
import kotlin.test.assertEquals

class AppLinksTest {
    /**
     * The in-app privacy link must be the policy published for the Play and App Store listings. It used to
     * point at a GitHub Pages file that does not exist (404, task 1004).
     */
    @Test
    fun privacyPolicyPointsAtThePublishedPage() {
        assertEquals("https://agent7jacob.com/privacy/techupdates", AppLinks.PRIVACY_POLICY)
    }

    /** Also the website on the store listings (task 2349). */
    @Test
    fun supportPageIsTheContactPage() {
        assertEquals("https://agent7jacob.com/support/", AppLinks.SUPPORT_PAGE)
    }

    @Test
    fun sourceRepoIsThePublicRepository() {
        assertEquals("https://github.com/agent7jacob-7177/tech-updates-android", AppLinks.SOURCE_REPO)
    }
}
