package com.sumoward.eggtimer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackProgressTest {
    @Test
    fun loopWrapIsProgressButRepeatedPositionIsAStall() {
        val progress = PlaybackProgress()
        assertFalse(progress.hasStalled(3_100))
        assertFalse(progress.hasStalled(600))
        assertFalse(progress.hasStalled(600))
        assertTrue(progress.hasStalled(600))
        progress.reset()
        assertFalse(progress.hasStalled(600))
    }
}
