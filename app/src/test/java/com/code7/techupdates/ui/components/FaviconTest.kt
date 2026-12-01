package com.code7.techupdates.ui.components

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.test.FakeImageLoaderEngine
import com.code7.techupdates.ui.theme.Code7Theme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(DelicateCoilApi::class)
class FaviconTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun tearDown() = SingletonImageLoader.reset()

    private fun show(engine: FakeImageLoaderEngine) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).components { add(engine) }.build())
        compose.setContent {
            Code7Theme(dynamicColor = false) { Favicon(url = "https://icons.example/x.ico", domain = "www.github.com") }
        }
        compose.waitForIdle()
    }

    @Test
    fun aSiteWithoutAnIcon_showsItsLetter() {
        // No image is registered, so every request fails, as for a 404 or an undecodable icon.
        show(FakeImageLoaderEngine.Builder().build())
        compose.onAllNodesWithTag(FaviconTags.LETTER, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun aLoadedIcon_replacesTheLetter() {
        show(FakeImageLoaderEngine.Builder().default(ColorImage(Color.Gray.toArgb(), width = 16, height = 16)).build())
        compose.onAllNodesWithTag(FaviconTags.LETTER, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun letter_skipsWwwAndPunctuation() {
        assertEquals("G", faviconLetter("www.github.com"))
        assertEquals("9", faviconLetter("9to5mac.com"))
        assertEquals("", faviconLetter(""))
    }
}
