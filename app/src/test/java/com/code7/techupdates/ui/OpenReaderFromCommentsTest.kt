package com.code7.techupdates.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The discussion's story header goes back to the reader it came from, or opens a reader when there is none. */
@RunWith(AndroidJUnit4::class)
class OpenReaderFromCommentsTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var nav: NavHostController

    private fun launch() {
        compose.setContent {
            nav = rememberNavController()
            val id = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType })
            NavHost(nav, startDestination = Routes.NEWS) {
                composable(Routes.NEWS) { Text("news") }
                composable(Routes.STORY, arguments = id) { Text("story") }
                composable(Routes.COMMENTS, arguments = id) { Text("comments") }
            }
        }
        compose.waitForIdle()
    }

    private fun go(block: NavHostController.() -> Unit) {
        compose.runOnUiThread { nav.block() }
        compose.waitForIdle()
    }

    private fun routes() =
        compose.runOnUiThread<List<String?>> { nav.currentBackStack.value.map { it.destination.route } }

    @Test
    fun fromTheReader_goesBackToIt() {
        launch()
        go { navigate(Routes.story("7")) }
        go { navigate(Routes.comments("7")) }
        go { openReaderFromComments("7") }
        assertEquals(listOf(Routes.NEWS, Routes.STORY), routes().filterNotNull().filter { it in ALL })
    }

    @Test
    fun fromTheFeed_opensTheReaderOnTop() {
        launch()
        go { navigate(Routes.comments("7")) }
        go { openReaderFromComments("7") }
        assertEquals(listOf(Routes.NEWS, Routes.COMMENTS, Routes.STORY), routes().filterNotNull().filter { it in ALL })
        assertEquals(
            "7",
            compose.runOnUiThread<String?> { nav.currentBackStackEntry?.arguments?.getString(Routes.ARG_ID) },
        )
    }

    @Test
    fun fromAnotherStorysReader_opensANewReader() {
        launch()
        go { navigate(Routes.story("1")) }
        go { navigate(Routes.comments("7")) }
        go { openReaderFromComments("7") }
        assertEquals(
            listOf(Routes.NEWS, Routes.STORY, Routes.COMMENTS, Routes.STORY),
            routes().filterNotNull().filter { it in ALL },
        )
    }

    private companion object {
        val ALL = setOf(Routes.NEWS, Routes.STORY, Routes.COMMENTS)
    }
}
