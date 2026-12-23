package com.code7.techupdates.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.code7.techupdates.data.HeroImageLookup
import com.code7.techupdates.uitest.FakeHeroImages
import com.code7.techupdates.uitest.awaitCondition
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HeroImageTest {
    @get:Rule
    val compose = createComposeRule()

    private val source = FakeHeroImages()
    private val seen = mutableListOf<HeroImageState>()
    private var provided: HeroImages? by mutableStateOf(HeroImages(source, allowed = true))
    private var url: String? by mutableStateOf("https://news.example/a")
    private var present by mutableStateOf(true)

    private val current get() = seen.last()

    private fun show() {
        compose.setContent {
            CompositionLocalProvider(LocalHeroImages provides provided) {
                if (present) seen += rememberHeroImage(url)
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun withoutTheLocal_isNoneAndNeverLooksUp() {
        provided = null
        show()
        assertEquals(HeroImageState.None, current)
        assertTrue(source.cachedCalls.isEmpty() && source.finds.isEmpty())
    }

    @Test
    fun whenNotAllowed_isNoneAndNeverLooksUp() {
        provided = HeroImages(source, allowed = false)
        show()
        assertEquals(HeroImageState.None, current)
        assertTrue(source.cachedCalls.isEmpty() && source.finds.isEmpty())
    }

    @Test
    fun withoutAUrl_isNone() {
        url = null
        show()
        assertEquals(HeroImageState.None, current)
        assertTrue(source.cachedCalls.isEmpty() && source.finds.isEmpty())
    }

    @Test
    fun rememberedPicture_isUsedWithoutAskingTheNetwork() {
        source.cachedAnswer = HeroImageLookup.Found("https://img.example/c.jpg")
        show()
        compose.awaitCondition { current == HeroImageState.Found("https://img.example/c.jpg") }
        assertTrue(source.finds.isEmpty())
    }

    @Test
    fun rememberedNoPicture_isNoneWithoutAskingTheNetwork() {
        source.cachedAnswer = HeroImageLookup.None
        show()
        compose.awaitCondition { current == HeroImageState.None }
        assertTrue(source.finds.isEmpty())
    }

    @Test
    fun unknownPicture_isLoadingThenFound() {
        source.gate = CompletableDeferred()
        source.found = "https://img.example/a.jpg"
        show()
        assertEquals(HeroImageState.Loading, current)
        source.gate?.complete(Unit)
        compose.awaitCondition { current == HeroImageState.Found("https://img.example/a.jpg") }
        assertEquals(listOf("https://news.example/a"), source.finds)
    }

    @Test
    fun pageWithoutPicture_isNone() {
        show()
        compose.awaitCondition { current == HeroImageState.None }
    }

    @Test
    fun turningImagesOff_dropsThePictureAndOnStartsTheLookup() {
        source.found = "https://img.example/a.jpg"
        show()
        compose.awaitCondition { current is HeroImageState.Found }

        provided = HeroImages(source, allowed = false)
        compose.waitForIdle()
        assertEquals(HeroImageState.None, current)
        val lookups = source.finds.size

        source.gate = CompletableDeferred()
        provided = HeroImages(source, allowed = true)
        compose.waitForIdle()
        assertEquals(HeroImageState.Loading, current)
        compose.awaitCondition { source.finds.size == lookups + 1 }
        source.gate?.complete(Unit)
        compose.awaitCondition { current is HeroImageState.Found }
    }

    @Test
    fun turningImagesOff_cancelsARunningLookup() {
        source.gate = CompletableDeferred()
        show()
        compose.awaitCondition { source.finds.size == 1 }
        provided = HeroImages(source, allowed = false)
        compose.waitForIdle()
        compose.awaitCondition { source.cancelled == 1 }
        assertEquals(HeroImageState.None, current)
    }

    @Test
    fun anotherUrl_neverShowsThePreviousPicture() {
        source.found = "https://img.example/a.jpg"
        show()
        compose.awaitCondition { current is HeroImageState.Found }
        val before = seen.size

        source.gate = CompletableDeferred()
        source.found = "https://img.example/b.jpg"
        url = "https://news.example/b"
        compose.waitForIdle()
        assertEquals(HeroImageState.Loading, current)
        assertFalse(seen.drop(before).any { it == HeroImageState.Found("https://img.example/a.jpg") })
        source.gate?.complete(Unit)
        compose.awaitCondition { current == HeroImageState.Found("https://img.example/b.jpg") }
    }

    @Test
    fun leavingTheComposition_cancelsTheLookup() {
        source.gate = CompletableDeferred()
        show()
        compose.awaitCondition { source.finds.size == 1 }
        present = false
        compose.waitForIdle()
        compose.awaitCondition { source.cancelled == 1 }
    }
}
