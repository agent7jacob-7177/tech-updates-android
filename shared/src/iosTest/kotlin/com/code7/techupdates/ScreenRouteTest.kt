package com.code7.techupdates

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ScreenRouteTest {
    @Test
    fun screenRoute_readsTopLevelAndDetailRoutes() {
        assertEquals("settings", screenRoute(listOf("/app", "-screen", "settings")))
        assertEquals("foryou", screenRoute(listOf("/app", "-screen", "foryou")))
        assertEquals("story/42", screenRoute(listOf("/app", "-screen", "story/42")))
        assertEquals("comments/7", screenRoute(listOf("/app", "-screen", "comments/7")))
    }

    @Test
    fun screenRoute_ignoresMissingOrUnknownScreens() {
        assertNull(screenRoute(listOf("/app")))
        assertNull(screenRoute(listOf("/app", "-screen")))
        assertNull(screenRoute(listOf("/app", "-screen", "story/{id}")))
        assertNull(screenRoute(listOf("/app", "-screen", "admin")))
    }

    @Test
    fun slowMessages_needTheLaunchArgument() {
        assertEquals(true, hasSlowMessages(listOf("/app", "-slowMessages", "true")))
        assertEquals(false, hasSlowMessages(listOf("/app", "-slowMessages", "false")))
        assertEquals(false, hasSlowMessages(listOf("/app")))
    }
}
