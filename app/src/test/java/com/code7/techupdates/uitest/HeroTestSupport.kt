package com.code7.techupdates.uitest

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.test.core.app.ApplicationProvider
import coil3.Image
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.intercept.Interceptor
import coil3.size.Size
import coil3.test.FakeImageLoaderEngine
import com.code7.techupdates.data.HeroImageLookup
import com.code7.techupdates.data.HeroImageSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import java.util.Collections

/** A [HeroImageSource] for tests: answers what it is told and notes what it was asked. */
class FakeHeroImages(
    var found: String? = null,
    var cachedAnswer: HeroImageLookup = HeroImageLookup.Unknown,
    /** Per article URL; an URL that is not here gets [found]. A null value means the page has no picture. */
    val answers: MutableMap<String, String?> = mutableMapOf(),
) : HeroImageSource {
    val finds: MutableList<String> = Collections.synchronizedList(mutableListOf())
    val cachedCalls: MutableList<String> = Collections.synchronizedList(mutableListOf())

    /** Lookups that were cancelled while waiting. */
    @Volatile var cancelled = 0

    /** When set, [find] waits for it. */
    @Volatile var gate: CompletableDeferred<Unit>? = null

    override suspend fun cached(articleUrl: String): HeroImageLookup {
        cachedCalls += articleUrl
        return cachedAnswer
    }

    override suspend fun find(articleUrl: String): String? {
        finds += articleUrl
        try {
            gate?.await()
        } catch (e: CancellationException) {
            cancelled++
            throw e
        }
        return if (answers.containsKey(articleUrl)) answers[articleUrl] else found
    }
}

/** Pictures for the hero tests: what Coil returns per URL, and what it was asked for. */
object HeroPictures {
    const val URL = "https://img.example/hero.jpg"

    /** Every request that reached the image loader, with the size it was asked to decode at. */
    val requests: MutableList<Pair<String, Size>> = Collections.synchronizedList(mutableListOf())

    /** A two-tone picture: a plain grey would not show how it is cropped. */
    fun picture(
        width: Int = 800,
        height: Int = 400,
    ): Image {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val paint =
            Paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        width.toFloat(),
                        height.toFloat(),
                        Color.DKGRAY,
                        Color.LTGRAY,
                        Shader.TileMode.CLAMP,
                    )
            }
        Canvas(bitmap).drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        return bitmap.asImage()
    }

    /** Replaces the loader of [DeterministicUiRule]: [pictures] by URL, anything else fails to load. */
    @OptIn(DelicateCoilApi::class)
    fun install(vararg pictures: Pair<String, Image>) {
        requests.clear()
        val engine =
            FakeImageLoaderEngine
                .Builder()
                .apply { pictures.forEach { (url, image) -> intercept(url, image) } }
                .build()
        val recorder =
            Interceptor { chain ->
                requests += chain.request.data.toString() to chain.size
                chain.proceed()
            }
        val context = ApplicationProvider.getApplicationContext<Context>()
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).components { add(recorder).add(engine) }.build())
    }
}
