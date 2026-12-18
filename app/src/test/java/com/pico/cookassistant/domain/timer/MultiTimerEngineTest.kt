package com.pico.cookassistant.domain.timer

import com.pico.cookassistant.domain.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiTimerEngineTest {

    @Test
    fun countdownToOvertime_firesInitialAnd15sRepeatAlertsUntilAcknowledged() {
        var fakeClockMs = 1_000L
        val engine = MultiTimerEngine { fakeClockMs }
        val timerId = engine.startTimer(label = "大火蒸鲈鱼", durationSeconds = 40)

        // At +15s => 25s remaining => within 30s warning threshold
        fakeClockMs = 16_000L
        val (warnItems, warnAlerts) = engine.tick()
        assertEquals(25, warnItems.single().remainingSeconds)
        assertTrue(warnItems.single().isWarningSoon)
        assertTrue(warnAlerts.isEmpty())

        // At +40s => 0s remaining => initial COMPLETED alert fires once
        fakeClockMs = 41_000L
        val (doneItems, doneAlerts) = engine.tick()
        assertEquals(TimerRiskStatus.COMPLETED, doneItems.single().status)
        assertEquals(1, doneAlerts.size)
        assertFalse(doneAlerts.single().isOvertimeRepeat)
        assertTrue(doneItems.single().isRinging)

        // At +56s => 15s overtime => +00:15 positive overtime count & urgent repeat alert fires
        fakeClockMs = 56_000L
        val (otItems, otAlerts) = engine.tick()
        assertEquals(TimerRiskStatus.OVERTIME, otItems.single().status)
        assertEquals(-15, otItems.single().remainingSeconds)
        assertEquals("+00:15", TimeFormat.formatClock(otItems.single().remainingSeconds))
        assertEquals(1, otAlerts.size)
        assertTrue(otAlerts.single().isOvertimeRepeat)

        // Acknowledge alarm => silences future 15s repeat alerts
        engine.acknowledgeAlarm(timerId)
        fakeClockMs = 75_000L
        val (silencedItems, silencedAlerts) = engine.tick()
        assertFalse(silencedItems.single().isRinging)
        assertTrue(silencedAlerts.isEmpty())
    }

    @Test
    fun pauseResumeAndAdd60sFromOvertime_restartsActiveCountdownCleanly() {
        var fakeClockMs = 10_000L
        val engine = MultiTimerEngine { fakeClockMs }
        val timerId = engine.startTimer(label = "焖可乐鸡翅", durationSeconds = 30)

        // Advance 10s -> 20s left -> pause
        fakeClockMs = 20_000L
        engine.togglePauseResume(timerId)

        // Clock moves 50s while paused -> still 20s left
        fakeClockMs = 70_000L
        assertEquals(20, engine.snapshot().single().remainingSeconds)
        assertEquals(TimerRiskStatus.PAUSED, engine.snapshot().single().status)

        // Resume and run into 10s overtime
        engine.togglePauseResume(timerId)
        fakeClockMs = 100_000L
        val (otSnapshot, _) = engine.tick()
        assertEquals(TimerRiskStatus.OVERTIME, otSnapshot.single().status)
        assertEquals(-10, otSnapshot.single().remainingSeconds)

        // Add +60s while in overtime -> resets back into 60s RUNNING countdown!
        engine.addSeconds(timerId, 60)
        val (restarted, postRestartAlerts) = engine.tick()
        assertEquals(TimerRiskStatus.RUNNING, restarted.single().status)
        assertEquals(60, restarted.single().remainingSeconds)
        assertFalse(restarted.single().isRinging)
        assertTrue(postRestartAlerts.isEmpty())
    }

    @Test
    fun addSecondsWhileRunning_preservesProgressRatioInsteadOfResettingToZero() {
        var fakeClockMs = 0L
        val engine = MultiTimerEngine { fakeClockMs }
        val timerId = engine.startTimer(label = "小火慢炖", durationSeconds = 100)

        // Advance 80s -> 20s left -> 80% complete
        fakeClockMs = 80_000L
        assertEquals(0.8f, engine.tick().first.single().progressFraction, 0.02f)

        // Add +20s -> 40s left out of 120s total -> 66.7% complete (never drops to 0%!)
        engine.addSeconds(timerId, 20)
        val afterExtend = engine.tick().first.single()
        assertEquals(40, afterExtend.remainingSeconds)
        assertTrue(afterExtend.progressFraction > 0.6f)
    }

    @Test
    fun resetTimer_restoresFullDurationAndClearsPausedOrOvertimeState() {
        var fakeClockMs = 5_000L
        val engine = MultiTimerEngine { fakeClockMs }
        val timerId = engine.startTimer(label = "腕上计时", durationSeconds = 90)

        fakeClockMs = 110_000L
        assertEquals(TimerRiskStatus.OVERTIME, engine.tick().first.single().status)

        engine.resetTimer(timerId)
        val resetItem = engine.tick().first.single()
        assertEquals(TimerRiskStatus.RUNNING, resetItem.status)
        assertEquals(90, resetItem.remainingSeconds)
        assertFalse(resetItem.isRinging)
    }
}
