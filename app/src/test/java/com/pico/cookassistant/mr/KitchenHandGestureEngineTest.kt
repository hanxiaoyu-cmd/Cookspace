package com.pico.cookassistant.mr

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

    /**
     * Builds an open-palm skeleton in OpenXR right-handed Y-up (-Z forward) space.
     * [palmOut] controls where the palmar surface faces (e.g. (0,0,1) faces user, (0,-1,0) faces stove).
     * Assumes fingers extend roughly along +Y.
     */
    private fun buildOpenPalmHand(
        isLeft: Boolean,
        palmPos: Vec3,
        palmOut: Vec3 = Vec3(0f, 0f, 1f),
        pinchValue: Float = 0.0f,
    ): HandSkeletonSnapshot {
        val normal = palmOut.normalized()
        val up = Vec3(0f, 1f, 0f)
        // Cross formula matching KitchenHandGestureEngine.computePalmNormal:
        // left: knuckleAxis = little - index; knuckleAxis cross fingerAxis = normal => knuckleAxis = fingerAxis cross normal
        // right: fingerAxis cross knuckleAxis = normal => knuckleAxis = normal cross fingerAxis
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

    private fun buildCurledGripHand(
        isLeft: Boolean,
        palmPos: Vec3,
        pinchValue: Float = 0.0f,
    ): HandSkeletonSnapshot {
        val base = buildOpenPalmHand(isLeft = isLeft, palmPos = palmPos, palmOut = Vec3(0f, 0f, 1f), pinchValue = pinchValue)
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

    private fun buildPinkyUpHand(
        isLeft: Boolean,
        palmPos: Vec3,
        pinchValue: Float = 0.0f,
    ): HandSkeletonSnapshot {
        val base = buildCurledGripHand(isLeft = isLeft, palmPos = palmPos, pinchValue = pinchValue)
        val wrist = palmPos + Vec3(0f, -0.06f, 0.01f)
        val littleProx = palmPos + Vec3(0.045f, 0.02f, 0f)
        return base.copy(
            wrist = wrist,
            thumbProximal = palmPos + Vec3(-0.04f, 0f, 0f),
            thumbDistal = palmPos + Vec3(-0.02f, -0.01f, -0.02f),
            thumbTip = palmPos + Vec3(-0.01f, -0.015f, -0.02f),
            indexProximal = palmPos + Vec3(-0.03f, 0.02f, -0.02f),
            indexTip = palmPos + Vec3(-0.03f, -0.02f, 0.01f),
            middleProximal = palmPos + Vec3(0f, 0.02f, -0.02f),
            middleTip = palmPos + Vec3(0f, -0.025f, 0.01f),
            ringProximal = palmPos + Vec3(0.025f, 0.02f, -0.02f),
            ringTip = palmPos + Vec3(0.025f, -0.02f, 0.01f),
            littleProximal = littleProx,
            littleTip = littleProx + Vec3(0f, 0.065f, 0f),
        )
    }

    private fun abs(v: Float): Float = kotlin.math.abs(v)

    @Test
    fun leftPalmFacingHeadRequiresHoldAndPreservesHysteresis() {
        val engine = KitchenHandGestureEngine()
        val palmPos = Vec3(-0.18f, 1.38f, -0.36f)
        val facingHand = buildOpenPalmHand(isLeft = true, palmPos = palmPos, palmOut = Vec3(0.25f, 0.25f, 0.92f))

        // Early hold (200ms): still priming, HUD not yet open
        engine.update(1000L, defaultHead, facingHand, null, emptyList())
        val early = engine.update(1200L, defaultHead, facingHand, null, emptyList())
        assertFalse(early.palmHud.visible)
        assertEquals(GesturePrimingKind.PALM_HUD, early.priming.kind)
        assertTrue(early.priming.progress > 0f)

        // Hold >= 450ms -> opens HUD cleanly
        val opened = engine.update(1480L, defaultHead, facingHand, null, emptyList())
        assertTrue(opened.palmHud.visible)
        assertTrue(opened.palmHud.position.y > palmPos.y)

        // Brief 250ms palm wobble / turn away stays open inside 380ms grace window
        val turnedAway = buildOpenPalmHand(isLeft = true, palmPos = palmPos, palmOut = Vec3(0f, -1f, 0f))
        val briefTurn = engine.update(1720L, defaultHead, turnedAway, null, emptyList())
        assertTrue(briefTurn.palmHud.visible)

        // Turning away for >= 380ms closes HUD cleanly
        val closed = engine.update(2120L, defaultHead, turnedAway, null, emptyList())
        assertFalse(closed.palmHud.visible)
    }

    @Test
    fun curledLeftHandHoldingPotDoesNotTriggerPalmHud() {
        val engine = KitchenHandGestureEngine()
        val curledLeft = buildCurledGripHand(isLeft = true, palmPos = Vec3(-0.16f, 1.36f, -0.38f))
        var visible = false
        for (t in 1000L..2000L step 25L) {
            val out = engine.update(t, defaultHead, curledLeft, null, emptyList())
            if (out.palmHud.visible) visible = true
        }
        assertFalse(visible)
    }

    @Test
    fun thumbsUpHoldAdvancesStepOnlyWhenSteady() {
        val engine = KitchenHandGestureEngine()
        val steadyThumb = buildThumbsUpHand(isLeft = false, palmPos = Vec3(0.18f, 1.42f, -0.40f))

        // Moving hand rapidly (shaking / wok toss speed > 0.35 m/s) resets hold and never fires
        for (i in 0..20) {
            val offsetX = if (i % 2 == 0) 0.0f else 0.04f // 0.04m / 0.025s = 1.6 m/s
            val movingThumb = buildThumbsUpHand(isLeft = false, palmPos = Vec3(0.18f + offsetX, 1.42f, -0.40f))
            val out = engine.update(1000L + i * 25L, defaultHead, null, movingThumb, emptyList())
            assertNull(out.action)
        }

        // Steady hold for 550ms -> fires NextStep once
        var fired: HandGestureAction? = null
        var sawPriming = false
        for (i in 0..26) {
            val t = 2000L + i * 25L
            val out = engine.update(t, defaultHead, null, steadyThumb, emptyList())
            if (out.priming.kind == GesturePrimingKind.THUMBS_UP_NEXT) sawPriming = true
            if (out.action != null) {
                fired = out.action
                break
            }
        }
        assertTrue(sawPriming)
        assertTrue(fired is HandGestureAction.NextStep)

        // Cooldown (1.35s) blocks immediate repeat even while holding
        val reTriggerDuringCooldown = engine.update(3200L, defaultHead, null, steadyThumb, emptyList())
        assertNull(reTriggerDuringCooldown.action)
    }

    @Test
    fun pinkyUpHoldMovesToPreviousStepOnlyWhenSteady() {
        val engine = KitchenHandGestureEngine()
        val steadyPinky = buildPinkyUpHand(isLeft = false, palmPos = Vec3(0.18f, 1.42f, -0.40f))

        // Unsteady moving pinky resets hold and never fires
        for (i in 0..20) {
            val offsetX = if (i % 2 == 0) 0.0f else 0.04f
            val movingPinky = buildPinkyUpHand(isLeft = false, palmPos = Vec3(0.18f + offsetX, 1.42f, -0.40f))
            val out = engine.update(1000L + i * 25L, defaultHead, null, movingPinky, emptyList())
            assertNull(out.action)
        }

        var fired: HandGestureAction? = null
        var sawPriming = false
        for (i in 0..26) {
            val out = engine.update(2000L + i * 25L, defaultHead, null, steadyPinky, emptyList())
            if (out.priming.kind == GesturePrimingKind.PINKY_UP_PREV) sawPriming = true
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
    fun ringingAlarmSilencedInPlaceByThumbsUpWithoutReachingClock() {
        val engine = KitchenHandGestureEngine()
        val distantClock = RingingClockTarget(timerId = "timer_1", position = Vec3(0.85f, 1.35f, -1.60f))

        // Open-palm waving does NOT silence alarm
        for (i in 0..8) {
            val x = 0.22f - i * 0.03f
            val waveHand = buildOpenPalmHand(isLeft = false, palmPos = Vec3(x, 1.44f, -0.42f), palmOut = Vec3(0f, 0f, 1f))
            val out = engine.update(1000L + i * 25L, defaultHead, null, waveHand, listOf(distantClock))
            assertNull(out.action)
        }

        // Steady Thumbs-Up in front of viewer silences distant alarm in place after 420ms
        val steadyThumb = buildThumbsUpHand(isLeft = false, palmPos = Vec3(0.18f, 1.42f, -0.40f))
        var silenceAction: HandGestureAction.SilenceAlarm? = null
        var sawAlarmPriming = false
        for (i in 0..22) {
            val out = engine.update(2000L + i * 25L, defaultHead, null, steadyThumb, listOf(distantClock))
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
}
