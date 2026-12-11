package com.sumoward.eggtimer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackProgressTest {
    @Test
    fun repeatedOutputFrameIsAStallButCounterWrapIsProgress() {
        val progress = PlaybackProgress()
        assertFalse(progress.hasStalled(-1))
        assertFalse(progress.hasStalled(0))
        assertFalse(progress.hasStalled(0))
        assertTrue(progress.hasStalled(0))
        progress.reset()
        assertFalse(progress.hasStalled(0))
    }
}
