package com.sumoward.eggtimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerTest {
    private val now = 1_000_000L

    @Test
    fun cookingPresetsMatchChromeDurations() {
        assertEquals(360_000L, Timer.cook(Preset.SOFT, now).millisLeft(now))
        assertEquals(480_000L, Timer.cook(Preset.MEDIUM, now).millisLeft(now))
        assertEquals(660_000L, Timer.cook(Preset.HARD, now).millisLeft(now))
    }

    @Test
    fun countdownUsesAbsoluteDeadlineAndFinishesAtOrAfterIt() {
        val cooking = Timer.cook(Preset.SOFT, now)
        val end = now + 360_000L

        assertEquals(1L, cooking.millisLeft(end - 1))
        assertEquals(cooking, cooking.finishIfDue(end - 1))
        val finished = cooking.finishIfDue(end)
        assertEquals(finished, cooking.finishIfDue(end + 5_000))
        assertEquals(0L, finished.millisLeft(end))
        assertNull(finished.endAtMillis)
        assertTrue(finished.ringing)
    }

    @Test
    fun acknowledgmentKeepsCompletionAndDoesNotRestartAlarm() {
        val finished = Timer.cook(Preset.SOFT, now).finishIfDue(now + 360_000L)
        val acknowledged = finished.stopAlarm()

        assertNull(acknowledged.endAtMillis)
        assertFalse(acknowledged.ringing)
        assertEquals(Phase.COOK, acknowledged.phase)
        assertEquals(acknowledged, acknowledged.finishIfDue(now + 500_000L))
    }

    @Test
    fun iceBathRequiresCompletedCookingAndStartsOnlyOnRequest() {
        val cooking = Timer.cook(Preset.MEDIUM, now)
        assertEquals(cooking, cooking.startIceBath(now + 10_000L))

        val finished = cooking.finishIfDue(now + 480_000L)
        assertEquals(Phase.COOK, finished.phase)
        val iceStart = now + 520_000L
        val iceBath = finished.startIceBath(iceStart)
        assertEquals(Phase.ICE_BATH, iceBath.phase)
        assertEquals(120_000L, iceBath.millisLeft(iceStart))
        assertFalse(iceBath.ringing)
        assertEquals(iceBath, iceBath.startIceBath(iceStart + 10_000L))

        val iceDone = iceBath.finishIfDue(iceStart + 120_000L)
        assertTrue(iceDone.ringing)
        assertEquals(iceDone, iceDone.startIceBath(iceStart + 120_000L))
    }
}
