package com.pico.cookassistant.mr

import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KitchenHandGestureEngineTest {

    private val defaultHead = HeadPoseSnapshot(
        position = Vec3(0f, 1.55f, 0f),
        forward = Vec3(0f, 0f, -1f),
        up = Vec3(0f, 1f, 0f),
        right = Vec3(1f, 0f, 0f),
    )

    private fun pitchedHead(pitchDownDeg: Float): HeadPoseSnapshot {
        val rad = Math.toRadians(pitchDownDeg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return HeadPoseSnapshot(
            position = Vec3(0f, 1.55f, 0f),
            forward = Vec3(0f, -s, -c).normalized(),
            up = Vec3(0f, c, -s).normalized(),
            right = Vec3(1f, 0f, 0f),
        )
    }

    /**
     * Builds an open-palm skeleton in OpenXR right-handed Y-up (-Z forward) space.
     */
    private fun buildOpenPalmHand(
        isLeft: Boolean,
        palmPos: Vec3,
        palmOut: Vec3 = Vec3(0f, 0f, 1f),
        pinchValue: Float = 0.0f,
    ): HandSkeletonSnapshot {
        val normal = palmOut.normalized()
        val up = Vec3(0f, 1f, 0f)
        val fingerAxis = if (abs(normal.dot(up)) > 0.9f) Vec3(0f, 0f, -1f) else up
        val knuckleDir = if (isLeft) {
            (fingerAxis cross normal).normalized()
        } else {
            (normal cross fingerAxis).normalized()
        }

        val wrist = palmPos - fingerAxis * 0.06f
        val indexProx = palmPos + fingerAxis * 0.04f - knuckleDir * 0.03f
        val middleProx = palmPos + fingerAxis * 0.045f
        val ringProx = palmPos + fingerAxis * 0.04f + knuckleDir * 0.025f
        val littleProx = palmPos + fingerAxis * 0.035f + knuckleDir * 0.045f
        val thumbProx = palmPos - knuckleDir * 0.04f

        return HandSkeletonSnapshot(
            isLeft = isLeft,
            pinchValue = pinchValue,
            wrist = wrist,
            palm = palmPos,
            thumbProximal = thumbProx,
            thumbDistal = thumbProx + fingerAxis * 0.03f - knuckleDir * 0.015f,
            thumbTip = thumbProx + fingerAxis * 0.055f - knuckleDir * 0.025f,
            indexProximal = indexProx,
            indexTip = indexProx + fingerAxis * 0.075f,
            middleProximal = middleProx,
            middleTip = middleProx + fingerAxis * 0.082f,
            ringProximal = ringProx,
            ringTip = ringProx + fingerAxis * 0.076f,
            littleProximal = littleProx,
            littleTip = littleProx + fingerAxis * 0.065f,
        )
    }

    /**
     * Builds a smartwatch-checking posture where the forearm runs horizontally or diagonally across the body
     * and the dorsal surface of the wrist faces toward the user's eyes.
     */
    private fun buildDorsalWristGlanceHand(
        isLeft: Boolean,
        wristPos: Vec3,
        fingerAxisOverride: Vec3? = null,
        pinchValue: Float = 0.0f,
    ): HandSkeletonSnapshot {
        val fingerAxis = (
            fingerAxisOverride ?: if (isLeft) {
                Vec3(0.92f, 0.12f, -0.35f)
            } else {
                Vec3(-0.92f, 0.12f, -0.35f)
            }
            ).normalized()
        val toHead = (defaultHead.position - wristPos).normalized()
        val palmNormal = (toHead * -1f).normalized()
        val knuckleDir = if (isLeft) {
            (fingerAxis cross palmNormal).normalized()
        } else {
            (palmNormal cross fingerAxis).normalized()
        }

        val palmPos = wristPos + fingerAxis * 0.055f
        val indexProx = wristPos + fingerAxis * 0.095f - knuckleDir * 0.03f
        val middleProx = wristPos + fingerAxis * 0.100f
        val ringProx = wristPos + fingerAxis * 0.095f + knuckleDir * 0.025f
        val littleProx = wristPos + fingerAxis * 0.088f + knuckleDir * 0.045f
        val thumbProx = wristPos + fingerAxis * 0.04f - knuckleDir * 0.035f

        return HandSkeletonSnapshot(
            isLeft = isLeft,
            pinchValue = pinchValue,
            wrist = wristPos,
            palm = palmPos,
            thumbProximal = thumbProx,
            thumbDistal = thumbProx + fingerAxis * 0.025f,
            thumbTip = thumbProx + fingerAxis * 0.045f,
            indexProximal = indexProx,
            indexTip = indexProx + fingerAxis * 0.03f + palmNormal * 0.035f,
            middleProximal = middleProx,
            middleTip = middleProx + fingerAxis * 0.03f + palmNormal * 0.035f,
            ringProximal = ringProx,
            ringTip = ringProx + fingerAxis * 0.03f + palmNormal * 0.035f,
            littleProximal = littleProx,
            littleTip = littleProx + fingerAxis * 0.028f + palmNormal * 0.032f,
        )
    }

    private fun buildCurledGripHand(
        isLeft: Boolean,
        palmPos: Vec3,
        palmOut: Vec3 = Vec3(0f, 0f, 1f),
        pinchValue: Float = 0.0f,
    ): HandSkeletonSnapshot {
        val base = buildOpenPalmHand(isLeft = isLeft, palmPos = palmPos, palmOut = palmOut, pinchValue = pinchValue)
        return base.copy(
            indexTip = base.indexProximal + Vec3(0f, -0.01f, 0.01f),
            middleTip = base.middleProximal + Vec3(0f, -0.01f, 0.01f),
            ringTip = base.ringProximal + Vec3(0f, -0.01f, 0.01f),
            littleTip = base.littleProximal + Vec3(0f, -0.01f, 0.01f),
        )
    }

    private fun buildThumbsUpHand(
        isLeft: Boolean,
        palmPos: Vec3,
        pinchValue: Float = 0.0f,
    ): HandSkeletonSnapshot {
        val base = buildCurledGripHand(isLeft = isLeft, palmPos = palmPos, pinchValue = pinchValue)
        val wrist = palmPos + Vec3(0f, -0.05f, 0.02f)
        val thumbProx = palmPos + Vec3(0f, 0.01f, 0f)
        return base.copy(
            wrist = wrist,
            thumbProximal = thumbProx,
            thumbDistal = thumbProx + Vec3(0f, 0.035f, 0f),
            thumbTip = thumbProx + Vec3(0f, 0.075f, 0f),
            indexProximal = palmPos + Vec3(0f, -0.01f, -0.02f),
            indexTip = palmPos + Vec3(0f, -0.02f, 0.01f),
            middleProximal = palmPos + Vec3(0f, -0.02f, -0.02f),
            middleTip = palmPos + Vec3(0f, -0.03f, 0.01f),
            ringProximal = palmPos + Vec3(0f, -0.03f, -0.02f),
            ringTip = palmPos + Vec3(0f, -0.04f, 0.01f),
            littleProximal = palmPos + Vec3(0f, -0.04f, -0.02f),
            littleTip = palmPos + Vec3(0f, -0.05f, 0.01f),
        )
    }

    private fun abs(v: Float): Float = kotlin.math.abs(v)

    @Test
    fun dorsalWristGlanceOpensAdjustableTimerHudIncludingDiagonalEyeGlanceAndKeepAlive() {
        val engine = KitchenHandGestureEngine()
        // Chest-height 48° bent-elbow watch glance while head mostly looks forward (minimal nod)
        val watchWristPos = Vec3(-0.08f, 1.18f, -0.34f)
        val diagonalForearm = Vec3(0.67f, 0.72f, -0.17f).normalized()
        val glanceHand = buildDorsalWristGlanceHand(
            isLeft = true,
            wristPos = watchWristPos,
            fingerAxisOverride = diagonalForearm,
        )

        // Early hold (200ms): primes WRIST_TIMER_HUD before opening
        engine.update(1000L, defaultHead, glanceHand, null, emptyList())
        val early = engine.update(1200L, defaultHead, glanceHand, null, emptyList())
        assertFalse(early.palmHud.visible)
        assertEquals(GesturePrimingKind.WRIST_TIMER_HUD, early.priming.kind)
        assertTrue(early.priming.progress > 0f)

        // Hold >= 320ms -> opens Wrist Timer HUD above wrist
        val opened = engine.update(1360L, defaultHead, glanceHand, null, emptyList())
        assertTrue(opened.palmHud.visible)
        assertTrue(opened.palmHud.isLeftWrist)
        assertTrue(opened.palmHud.position.y > watchWristPos.y)

        // Opposite hand tapping/adjusting HUD while temporarily occluding tracked wrist
        engine.notifyWristHudInteraction(1500L)
        val occludedDuringTap = engine.update(2200L, defaultHead, null, null, emptyList())
        assertTrue(occludedDuringTap.palmHud.visible)

        // Dropping arm down toward stove after interaction window closes HUD after grace
        val droppedArm = buildCurledGripHand(isLeft = true, palmPos = Vec3(-0.18f, 0.90f, -0.35f))
        engine.update(4200L, defaultHead, droppedArm, null, emptyList())
        val closed = engine.update(4600L, defaultHead, droppedArm, null, emptyList())
        assertFalse(closed.palmHud.visible)
    }

    @Test
    fun uprightPanelPokingAndCurledPotGripDoNotTriggerWristTimerHud() {
        val engine = KitchenHandGestureEngine()
        val uprightPokingHand = buildCurledGripHand(
            isLeft = false,
            palmPos = Vec3(0.08f, 1.38f, -0.40f),
            palmOut = Vec3(0f, 0f, -1f),
        )
        val lowGripLeft = buildCurledGripHand(isLeft = true, palmPos = Vec3(-0.18f, 0.98f, -0.38f))

        for (t in 1000L..2200L step 25L) {
            val out = engine.update(t, defaultHead, lowGripLeft, uprightPokingHand, emptyList())
            assertFalse(out.palmHud.visible)
        }
    }

    @Test
    fun rightThumbsUpToleratesHeadPitchAndSingleFrameJitterWhileRejectingShaking() {
        val engine = KitchenHandGestureEngine()
        val chestThumbsUp = buildThumbsUpHand(isLeft = false, palmPos = Vec3(0.18f, 1.25f, -0.38f))

        // Rapid sustained movement (1.6 m/s) resets hold and never fires
        for (i in 0..20) {
            val offsetX = if (i % 2 == 0) 0.0f else 0.04f
            val movingThumb = buildThumbsUpHand(isLeft = false, palmPos = Vec3(0.18f + offsetX, 1.25f, -0.38f))
            val out = engine.update(1000L + i * 25L, defaultHead, null, movingThumb, emptyList())
            assertNull(out.action)
        }

        // Steady vertical thumb with user looking 30° down and a single-frame 9mm optical jitter spike still succeeds
        val pitchedDown = pitchedHead(30f)
        var fired: HandGestureAction? = null
        var sawPriming = false
        for (i in 0..24) {
            val jitter = if (i == 6) Vec3(0.009f, 0f, 0f) else Vec3(0f, 0f, 0f)
            val handWithJitter = buildThumbsUpHand(isLeft = false, palmPos = Vec3(0.18f, 1.25f, -0.38f) + jitter)
            val out = engine.update(2000L + i * 25L, pitchedDown, null, handWithJitter, emptyList())
            if (out.priming.kind == GesturePrimingKind.RIGHT_THUMBS_UP_NEXT) sawPriming = true
            if (out.action != null) {
                fired = out.action
                break
            }
        }
        assertTrue(sawPriming)
        assertTrue(fired is HandGestureAction.NextStep)

        // Cooldown blocks immediate repeat
        val reTriggerDuringCooldown = engine.update(3200L, pitchedDown, null, chestThumbsUp, emptyList())
        assertNull(reTriggerDuringCooldown.action)
    }

    @Test
    fun leftThumbsUpHoldMovesToPreviousStepAndBothHandsCancelOut() {
        val engine = KitchenHandGestureEngine()
        val steadyLeftThumb = buildThumbsUpHand(isLeft = true, palmPos = Vec3(-0.18f, 1.32f, -0.40f))
        val steadyRightThumb = buildThumbsUpHand(isLeft = false, palmPos = Vec3(0.18f, 1.32f, -0.40f))

        // Both hands giving thumbs-up simultaneously is ambiguous -> neither fires
        for (i in 0..25) {
            val out = engine.update(1000L + i * 25L, defaultHead, steadyLeftThumb, steadyRightThumb, emptyList())
            assertNull(out.action)
        }

        // Left Thumbs-Up alone -> fires PrevStep
        var fired: HandGestureAction? = null
        var sawPriming = false
        for (i in 0..24) {
            val out = engine.update(2000L + i * 25L, defaultHead, steadyLeftThumb, null, emptyList())
            if (out.priming.kind == GesturePrimingKind.LEFT_THUMBS_UP_PREV) sawPriming = true
            if (out.action != null) {
                fired = out.action
                break
            }
        }
        assertTrue(sawPriming)
        assertTrue(fired is HandGestureAction.PrevStep)
    }

    @Test
    fun horizontalHandWavingDoesNotSwitchSteps() {
        val engine = KitchenHandGestureEngine()

        for (i in 0..10) {
            val x = 0.18f - i * 0.035f
            val hand = buildOpenPalmHand(isLeft = false, palmPos = Vec3(x, 1.42f, -0.42f), palmOut = Vec3(0f, 0f, 1f))
            val out = engine.update(1000L + i * 25L, defaultHead, null, hand, emptyList())
            assertNull(out.action)
        }

        for (i in 0..10) {
            val x = -0.14f + i * 0.036f
            val hand = buildOpenPalmHand(isLeft = false, palmPos = Vec3(x, 1.42f, -0.42f), palmOut = Vec3(0f, 0f, 1f))
            val out = engine.update(2000L + i * 25L, defaultHead, null, hand, emptyList())
            assertNull(out.action)
        }
    }

    @Test
    fun ringingAlarmSilencedInPlaceByEitherHandThumbsUp() {
        val engine = KitchenHandGestureEngine()
        val distantClock = RingingClockTarget(timerId = "timer_1", position = Vec3(0.85f, 1.35f, -1.60f))

        // Open-palm waving does NOT silence alarm
        for (i in 0..8) {
            val x = 0.22f - i * 0.03f
            val waveHand = buildOpenPalmHand(isLeft = false, palmPos = Vec3(x, 1.44f, -0.42f), palmOut = Vec3(0f, 0f, 1f))
            val out = engine.update(1000L + i * 25L, defaultHead, null, waveHand, listOf(distantClock))
            assertNull(out.action)
        }

        // Steady Left Thumbs-Up in front of viewer silences distant alarm in place after 420ms
        val steadyLeftThumb = buildThumbsUpHand(isLeft = true, palmPos = Vec3(-0.18f, 1.32f, -0.40f))
        var silenceAction: HandGestureAction.SilenceAlarm? = null
        var sawAlarmPriming = false
        for (i in 0..22) {
            val out = engine.update(2000L + i * 25L, defaultHead, steadyLeftThumb, null, listOf(distantClock))
            if (out.priming.kind == GesturePrimingKind.THUMBS_UP_SILENCE_ALARM) sawAlarmPriming = true
            if (out.action is HandGestureAction.SilenceAlarm) {
                silenceAction = out.action as HandGestureAction.SilenceAlarm
                break
            }
        }
        assertTrue(sawAlarmPriming)
        assertNotNull(silenceAction)
        assertEquals("timer_1", silenceAction!!.timerId)
    }

    @Test
    fun seatedRestingLapHandDoesNotOpenWristHudOrBlockThumbsUp() {
        val engine = KitchenHandGestureEngine()
        val seatedHead = HeadPoseSnapshot(
            position = Vec3(0f, 1.10f, 0f),
            forward = Vec3(0f, -0.35f, -0.94f).normalized(),
            up = Vec3(0f, 0.94f, -0.35f).normalized(),
            right = Vec3(1f, 0f, 0f),
        )
        // Left hand resting on thigh/armrest pointing forward (-Z)
        val restingLeftLap = HandSkeletonSnapshot(
            isLeft = true,
            pinchValue = 0.0f,
            wrist = Vec3(-0.20f, 0.68f, -0.25f),
            palm = Vec3(-0.20f, 0.68f, -0.31f),
            thumbProximal = Vec3(-0.17f, 0.69f, -0.30f),
            thumbDistal = Vec3(-0.15f, 0.69f, -0.32f),
            thumbTip = Vec3(-0.14f, 0.69f, -0.35f),
            indexProximal = Vec3(-0.18f, 0.68f, -0.35f),
            indexTip = Vec3(-0.18f, 0.67f, -0.40f),
            middleProximal = Vec3(-0.20f, 0.68f, -0.355f),
            middleTip = Vec3(-0.20f, 0.67f, -0.41f),
            ringProximal = Vec3(-0.22f, 0.68f, -0.35f),
            ringTip = Vec3(-0.22f, 0.67f, -0.40f),
            littleProximal = Vec3(-0.24f, 0.68f, -0.34f),
            littleTip = Vec3(-0.24f, 0.67f, -0.39f),
        )

        for (i in 0..30) {
            val out = engine.update(1000L + i * 25L, seatedHead, restingLeftLap, null, emptyList())
            assertFalse(out.palmHud.visible)
            assertNull(out.action)
        }

        // Now user raises left hand for Thumbs-Up -> must trigger PrevStep cleanly
        val raisedLeftThumb = buildThumbsUpHand(isLeft = true, palmPos = Vec3(-0.18f, 0.96f, -0.38f))
        var prevAction: HandGestureAction? = null
        for (i in 0..24) {
            val out = engine.update(2000L + i * 25L, seatedHead, raisedLeftThumb, null, emptyList())
            if (out.action != null) {
                prevAction = out.action
                break
            }
        }
        assertTrue(prevAction is HandGestureAction.PrevStep)
    }

    @Test
    fun leftThumbsUpWithElevatedOpticalPinchAndInwardTiltFiresPrevStepEvenAfterWristHudOpen() {
        val engine = KitchenHandGestureEngine()
        val watchWristPos = Vec3(-0.08f, 1.24f, -0.34f)
        val glanceHand = buildDorsalWristGlanceHand(
            isLeft = true,
            wristPos = watchWristPos,
            fingerAxisOverride = Vec3(0.85f, 0.35f, -0.20f).normalized(),
        )

        // Open wrist timer HUD on left wrist
        var opened = false
        for (i in 0..20) {
            val out = engine.update(1000L + i * 25L, defaultHead, glanceHand, null, emptyList())
            if (out.palmHud.visible) {
                opened = true
                break
            }
        }
        assertTrue(opened)

        // Immediately switch left hand to an inward ~35 deg tilted Thumbs-Up with optical pinchValue = 0.55f
        val base = buildThumbsUpHand(isLeft = true, palmPos = Vec3(-0.16f, 1.32f, -0.40f), pinchValue = 0.55f)
        val tiltedDir = Vec3(0.57f, 0.82f, 0f).normalized()
        val nonDominantLeftThumb = base.copy(
            thumbDistal = base.thumbProximal + tiltedDir * 0.036f,
            thumbTip = base.thumbProximal + tiltedDir * 0.072f,
        )

        var prevAction: HandGestureAction? = null
        var hudClosed = false
        for (i in 0..24) {
            val out = engine.update(2000L + i * 25L, defaultHead, nonDominantLeftThumb, null, emptyList())
            if (!out.palmHud.visible) hudClosed = true
            if (out.action != null) {
                prevAction = out.action
                break
            }
        }
        assertTrue(hudClosed)
        assertTrue(prevAction is HandGestureAction.PrevStep)
    }

    @Test
    fun bothWristsWatchGlanceAndInnerWristOpenPalmGlanceMaintainMinimumComfortableDistance() {
        // Test right wrist transverse watch glance
        val rightEngine = KitchenHandGestureEngine()
        val closeRightWristPos = Vec3(0.06f, 1.38f, -0.24f)
        val rightWatchHand = buildDorsalWristGlanceHand(
            isLeft = false,
            wristPos = closeRightWristPos,
            fingerAxisOverride = Vec3(-0.88f, 0.28f, -0.15f).normalized(),
        )
        var rightOut: HandGestureFrameOutput? = null
        for (i in 0..20) {
            val out = rightEngine.update(1000L + i * 25L, defaultHead, null, rightWatchHand, emptyList())
            if (out.palmHud.visible) {
                rightOut = out
                break
            }
        }
        assertNotNull(rightOut)
        assertFalse(rightOut!!.palmHud.isLeftWrist)
        assertTrue(rightOut.palmHud.position.distanceTo(defaultHead.position) >= 0.34f)

        // Test left inner-wrist open-palm glance facing eyes
        val leftInnerEngine = KitchenHandGestureEngine()
        val innerPalmHand = buildOpenPalmHand(
            isLeft = true,
            palmPos = Vec3(-0.06f, 1.32f, -0.32f),
            palmOut = Vec3(0.15f, 0.65f, 0.74f).normalized(),
        )
        var innerOut: HandGestureFrameOutput? = null
        for (i in 0..20) {
            val out = leftInnerEngine.update(1000L + i * 25L, defaultHead, innerPalmHand, null, emptyList())
            if (out.palmHud.visible) {
                innerOut = out
                break
            }
        }
        assertNotNull(innerOut)
        assertTrue(innerOut!!.palmHud.isLeftWrist)
        assertTrue(innerOut.palmHud.position.distanceTo(defaultHead.position) >= 0.34f)
    }
}
