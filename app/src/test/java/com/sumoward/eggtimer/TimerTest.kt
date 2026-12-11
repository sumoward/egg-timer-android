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
        assertNull(finished.endAtElapsedMillis)
        assertTrue(finished.ringing)
    }

    @Test
    fun explicitDurationSetsDeadlineAndProgressForEachPhase() {
        val cooking = Timer.cook(Preset.HARD, now, seconds = 5)
        assertEquals(5, cooking.totalSeconds)
        assertEquals(5_000L, cooking.millisLeft(now))

        val coolStart = now + 5_000L
        val cooled = cooking.finishIfDue(coolStart).startIceBath(coolStart, seconds = 6)
        assertEquals(6, cooled.totalSeconds)
        assertEquals(6_000L, cooled.millisLeft(coolStart))
        assertTrue(cooled.finishIfDue(coolStart + 6_000L).ringing)
    }

    @Test
    fun acknowledgmentKeepsCompletionAndDoesNotRestartAlarm() {
        val finished = Timer.cook(Preset.SOFT, now).finishIfDue(now + 360_000L)
        val acknowledged = finished.stopAlarm()

        assertNull(acknowledged.endAtElapsedMillis)
        assertFalse(acknowledged.ringing)
        assertEquals(Phase.COOK, acknowledged.phase)
        assertEquals(acknowledged, acknowledged.finishIfDue(now + 500_000L))
    }

    @Test
    fun canSkipIceBathAfterAcknowledgingCookingCompletion() {
        val cooking = Timer.cook(Preset.SOFT, now)
        val finished = cooking.finishIfDue(now + Preset.SOFT.seconds * 1000L)

        assertEquals(cooking, cooking.dismissCompletion())
        assertEquals(finished, finished.dismissCompletion())
        assertNull(finished.stopAlarm().dismissCompletion())
    }

    @Test
    fun sameBootRestoreIgnoresClockChanges() {
        assertEquals(5_000L, restoreElapsedDeadline(5_000L, 15_000L, true, 2_000L, 900_000L, 360))
        assertEquals(5_000L, restoreElapsedDeadline(5_000L, 15_000L, true, 2_000L, 100L, 360))
    }

    @Test
    fun rebootRestoresRemainingTimeOrCompletesAnOverdueTimer() {
        assertEquals(4_000L, restoreElapsedDeadline(5_000L, 15_000L, false, 2_000L, 13_000L, 360))
        val overdue = restoreElapsedDeadline(5_000L, 15_000L, false, 2_000L, 16_000L, 360)
        assertTrue(Timer(Preset.SOFT, Phase.COOK, overdue).finishIfDue(2_000L).ringing)
    }

    @Test
    fun pausingFreezesEachPhaseAndResumingUsesTheRemainingTime() {
        val cooking = Timer.cook(Preset.SOFT, now, seconds = 5)
        val cooling = cooking.finishIfDue(now + 5_000L).startIceBath(now, seconds = 5)
        val later = now + 100_000L
        for (running in listOf(cooking, cooling)) {
            val paused = running.pause(now + 1_250L)
            assertTrue(paused.isActive)
            assertNull(paused.endAtElapsedMillis)
            assertEquals(3_750L, paused.millisLeft(later))
            assertEquals(paused, paused.pause(later))
            assertEquals(paused, paused.finishIfDue(later))
            assertEquals(paused, paused.dismissCompletion())
            assertEquals(paused, paused.startIceBath(later))

            val resumed = paused.resume(later)
            assertEquals(running.phase, resumed.phase)
            assertEquals(running.totalSeconds, resumed.totalSeconds)
            assertNull(resumed.pausedMillis)
            assertEquals(resumed, resumed.resume(later + 1_000L))
            assertFalse(resumed.finishIfDue(later + 3_749L).ringing)
            assertTrue(resumed.finishIfDue(later + 3_750L).ringing)
            assertTrue(running.pause(now + 5_000L).ringing)
        }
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
