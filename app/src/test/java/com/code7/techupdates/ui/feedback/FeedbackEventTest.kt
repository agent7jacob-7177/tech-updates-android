package com.code7.techupdates.ui.feedback

import com.code7.techupdates.resources.Res
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FeedbackEventTest {
    @Test
    fun everyEvent_hasAWavFile() =
        runTest {
            FeedbackEvent.soundFiles.forEach { file ->
                val head = Res.readBytes("${FeedbackEvent.SOUND_DIR}/$file").decodeToString(0, 4)
                assertEquals(file, "RIFF", head)
            }
        }
}
