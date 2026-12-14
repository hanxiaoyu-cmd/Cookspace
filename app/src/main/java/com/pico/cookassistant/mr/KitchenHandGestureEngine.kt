package com.pico.cookassistant.mr

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Pure-Kotlin 3D vector in PICO Spatial Stage (OpenXR right-handed Y-up, -Z forward) meters.
 */
data class Vec3(
    val x: Float,
    val y: Float,
    val z: Float,
) {
    operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)

    operator fun times(scalar: Float): Vec3 = Vec3(x * scalar, y * scalar, z * scalar)

    fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

    infix fun cross(other: Vec3): Vec3 = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x,
    )

    fun length(): Float = sqrt(x * x + y * y + z * z)

    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-5f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 0f)
    }

    fun distanceTo(other: Vec3): Float = (this - other).length()
}

/**
 * Minimal 13-joint Stage-space snapshot of one tracked hand for pose/gesture classification.
 */
data class HandSkeletonSnapshot(
    val isLeft: Boolean,
    val pinchValue: Float,
    val wrist: Vec3,
    val palm: Vec3,
    val thumbProximal: Vec3,
    val thumbDistal: Vec3,
    val thumbTip: Vec3,
    val indexProximal: Vec3,
    val indexTip: Vec3,
    val middleProximal: Vec3,
    val middleTip: Vec3,
    val ringProximal: Vec3,
    val ringTip: Vec3,
    val littleProximal: Vec3,
    val littleTip: Vec3,
)

data class HeadPoseSnapshot(
    val position: Vec3,
    val forward: Vec3,
    val up: Vec3,
    val right: Vec3,
)

data class RingingClockTarget(
    val timerId: String,
    val position: Vec3,
)

enum class GesturePrimingKind {
    NONE,
    PALM_HUD,
    THUMBS_UP_NEXT,
}

data class GesturePrimingState(
    val kind: GesturePrimingKind = GesturePrimingKind.NONE,
    val label: String = "",
    val progress: Float = 0f,
)

data class PalmHudTransform(
    val visible: Boolean = false,
    val position: Vec3 = Vec3(0f, 0f, 0f),
    val yawDeg: Float = 0f,
    val pitchDeg: Float = 0f,
)

sealed class HandGestureAction(val sourceLabel: String) {
    class NextStep(sourceLabel: String) : HandGestureAction(sourceLabel)

    class PrevStep(sourceLabel: String) : HandGestureAction(sourceLabel)

    class SilenceAlarm(val timerId: String?, sourceLabel: String) : HandGestureAction(sourceLabel)
}

data class HandGestureFrameOutput(
    val palmHud: PalmHudTransform,
    val priming: GesturePrimingState,
    val action: HandGestureAction?,
)

/**
 * Pure-JVM anti-false-trigger hand gesture & left-palm mini HUD state machine for kitchen MR.
 * Designed for Robust Mode (防误触稳健模式): requires sustained holds or deliberate raised swipes
 * with hysteresis and refractory cooldowns so stirring, chopping, or pot-holding never false-fires.
 */
class KitchenHandGestureEngine {
    companion object {
        const val PALM_HOLD_OPEN_MS = 450L
        const val PALM_CLOSE_GRACE_MS = 380L
        const val THUMBS_UP_HOLD_MS = 550L
        const val THUMBS_UP_MAX_SPEED_MPS = 0.35f
        const val SWIPE_WINDOW_MS = 380L
        const val SWIPE_MIN_OPEN_MS = 120L
        const val SWIPE_MIN_SAMPLES = 4
        const val SWIPE_STEP_MIN_DIST_M = 0.22f
        const val SWIPE_ALARM_MIN_DIST_M = 0.17f
        const val SWIPE_MIN_SPEED_MPS = 0.62f
        const val ALARM_PAT_RADIUS_M = 0.17f
        const val ALARM_DOWN_PAT_DIST_M = 0.15f
        const val GESTURE_COOLDOWN_MS = 1350L
        const val ALARM_COOLDOWN_MS = 1200L
    }

    private data class MotionSample(
        val timestampMs: Long,
        val position: Vec3,
    )

    private var isPalmHudOpen = false
    private var palmHoldStartMs: Long? = null
    private var palmCloseStartMs: Long? = null
    private var smoothedPalmHudPos: Vec3? = null

    private var thumbsHoldStartMs: Long? = null
    private var thumbsHoldIsLeft: Boolean? = null
    private var thumbsPrevTimestampMs: Long? = null
    private var thumbsPrevPalmPos: Vec3? = null

    private val leftSwipeSamples = ArrayDeque<MotionSample>()
    private val rightSwipeSamples = ArrayDeque<MotionSample>()
    private val leftAlarmSamples = ArrayDeque<MotionSample>()
    private val rightAlarmSamples = ArrayDeque<MotionSample>()

    private var cooldownUntilMs = 0L

    fun reset() {
        isPalmHudOpen = false
        palmHoldStartMs = null
        palmCloseStartMs = null
        smoothedPalmHudPos = null
        clearThumbsUp()
        leftSwipeSamples.clear()
        rightSwipeSamples.clear()
        leftAlarmSamples.clear()
        rightAlarmSamples.clear()
        cooldownUntilMs = 0L
    }

    fun update(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
        ringingClocks: List<RingingClockTarget>,
    ): HandGestureFrameOutput {
        val (palmHud, palmPriming) = updateLeftPalmHud(timestampMs, head, leftHand)

        if (timestampMs < cooldownUntilMs) {
            clearThumbsUp()
            leftSwipeSamples.clear()
            rightSwipeSamples.clear()
            leftAlarmSamples.clear()
            rightAlarmSamples.clear()
            return HandGestureFrameOutput(
                palmHud = palmHud,
                priming = palmPriming,
                action = null,
            )
        }

        // Priority 1: Alarm silence when any kitchen timer is actively ringing
        if (ringingClocks.isNotEmpty()) {
            clearThumbsUp()
            leftSwipeSamples.clear()
            rightSwipeSamples.clear()

            val directPat = checkDirectClockPat(leftHand, rightHand, ringingClocks)
            if (directPat != null) {
                triggerCooldown(timestampMs, ALARM_COOLDOWN_MS)
                return HandGestureFrameOutput(palmHud, palmPriming, directPat)
            }

            val airWave = checkAlarmAirWave(timestampMs, head, leftHand, rightHand, ringingClocks)
            if (airWave != null) {
                triggerCooldown(timestampMs, ALARM_COOLDOWN_MS)
                return HandGestureFrameOutput(palmHud, palmPriming, airWave)
            }

            return HandGestureFrameOutput(palmHud, palmPriming, null)
        } else {
            leftAlarmSamples.clear()
            rightAlarmSamples.clear()
        }

        // Priority 2: Steady Thumbs-Up hold (550ms) -> Next Step
        val (thumbsAction, thumbsPriming) = updateThumbsUpHold(timestampMs, head, leftHand, rightHand)
        if (thumbsAction != null) {
            triggerCooldown(timestampMs, GESTURE_COOLDOWN_MS)
            return HandGestureFrameOutput(
                palmHud = palmHud,
                priming = GesturePrimingState(),
                action = thumbsAction,
            )
        }

        // Priority 3: Deliberate raised open-palm horizontal swipe -> Next / Prev Step
        val swipeAction = checkOpenPalmHorizontalSwipe(timestampMs, head, leftHand, rightHand)
        if (swipeAction != null) {
            clearThumbsUp()
            triggerCooldown(timestampMs, GESTURE_COOLDOWN_MS)
            return HandGestureFrameOutput(
                palmHud = palmHud,
                priming = GesturePrimingState(),
                action = swipeAction,
            )
        }

        val combinedPriming = when {
            thumbsPriming.kind != GesturePrimingKind.NONE -> thumbsPriming
            else -> palmPriming
        }
        return HandGestureFrameOutput(
            palmHud = palmHud,
            priming = combinedPriming,
            action = null,
        )
    }

    private fun triggerCooldown(timestampMs: Long, durationMs: Long) {
        cooldownUntilMs = timestampMs + durationMs
        leftSwipeSamples.clear()
        rightSwipeSamples.clear()
        leftAlarmSamples.clear()
        rightAlarmSamples.clear()
        clearThumbsUp()
    }

    private fun clearThumbsUp() {
        thumbsHoldStartMs = null
        thumbsHoldIsLeft = null
        thumbsPrevTimestampMs = null
        thumbsPrevPalmPos = null
    }

    private fun updateLeftPalmHud(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
    ): Pair<PalmHudTransform, GesturePrimingState> {
        val candidateValid = leftHand != null && isLeftPalmFacingHead(head, leftHand, isPalmHudOpen)
        var priming = GesturePrimingState()

        if (!isPalmHudOpen) {
            if (candidateValid) {
                val start = palmHoldStartMs ?: timestampMs.also { palmHoldStartMs = it }
                val elapsed = (timestampMs - start).coerceAtLeast(0L)
                if (elapsed >= PALM_HOLD_OPEN_MS) {
                    isPalmHudOpen = true
                    palmHoldStartMs = null
                    palmCloseStartMs = null
                    smoothedPalmHudPos = computeRawPalmHudPos(head, leftHand!!)
                } else if (elapsed > 80L) {
                    val progress = (elapsed.toFloat() / PALM_HOLD_OPEN_MS.toFloat()).coerceIn(0f, 1f)
                    priming = GesturePrimingState(
                        kind = GesturePrimingKind.PALM_HUD,
                        label = "翻掌展开随身表盘",
                        progress = progress,
                    )
                }
            } else {
                palmHoldStartMs = null
            }
        } else {
            if (candidateValid) {
                palmCloseStartMs = null
            } else {
                val closeStart = palmCloseStartMs ?: timestampMs.also { palmCloseStartMs = it }
                if (timestampMs - closeStart >= PALM_CLOSE_GRACE_MS) {
                    isPalmHudOpen = false
                    palmCloseStartMs = null
                    palmHoldStartMs = null
                    smoothedPalmHudPos = null
                }
            }
        }

        if (!isPalmHudOpen) {
            return PalmHudTransform(visible = false) to priming
        }

        val currentPos = if (leftHand != null && isValidHand(leftHand)) {
            val target = computeRawPalmHudPos(head, leftHand)
            val prev = smoothedPalmHudPos
            val next = if (prev == null) target else prev * 0.72f + target * 0.28f
            smoothedPalmHudPos = next
            next
        } else {
            smoothedPalmHudPos ?: return PalmHudTransform(visible = false) to priming
        }

        val toHead = head.position - currentPos
        val yawDeg = Math.toDegrees(atan2(toHead.x.toDouble(), toHead.z.toDouble())).toFloat()
        val horiz = hypot(toHead.x.toDouble(), toHead.z.toDouble()).coerceAtLeast(1e-4)
        val pitchDeg = (-Math.toDegrees(atan2(toHead.y.toDouble(), horiz)))
            .toFloat()
            .coerceIn(-45f, 45f)

        return PalmHudTransform(
            visible = true,
            position = currentPos,
            yawDeg = yawDeg,
            pitchDeg = pitchDeg,
        ) to GesturePrimingState()
    }

    private fun computeRawPalmHudPos(head: HeadPoseSnapshot, leftHand: HandSkeletonSnapshot): Vec3 {
        val toHeadDir = (head.position - leftHand.palm).normalized()
        val upNorm = head.up.normalized()
        return leftHand.palm + upNorm * 0.095f + toHeadDir * 0.035f
    }

    private fun isLeftPalmFacingHead(
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot,
        currentlyOpen: Boolean,
    ): Boolean {
        if (!isValidHand(leftHand)) return false
        val dist = head.position.distanceTo(leftHand.palm)
        if (dist !in 0.18f..0.72f) return false
        val fromHeadDir = (leftHand.palm - head.position).normalized()
        if (fromHeadDir.dot(head.forward.normalized()) <= 0.42f) return false
        if (!isOpenPalm(leftHand)) return false

        val toHeadDir = (head.position - leftHand.palm).normalized()
        val palmNormal = computePalmNormal(leftHand)
        val minNormalDot = if (currentlyOpen) 0.32f else 0.58f
        return palmNormal.dot(toHeadDir) > minNormalDot
    }

    private fun checkDirectClockPat(
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
        ringingClocks: List<RingingClockTarget>,
    ): HandGestureAction.SilenceAlarm? {
        val hands = listOfNotNull(rightHand, leftHand).filter { isValidHand(it) }
        for (hand in hands) {
            for (clock in ringingClocks) {
                if (hand.palm.distanceTo(clock.position) <= ALARM_PAT_RADIUS_M) {
                    return HandGestureAction.SilenceAlarm(clock.timerId, "轻拍闹钟")
                }
            }
        }
        return null
    }

    private fun checkAlarmAirWave(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
        ringingClocks: List<RingingClockTarget>,
    ): HandGestureAction.SilenceAlarm? {
        val firstTimerId = ringingClocks.firstOrNull()?.timerId
        val pairs = listOf(
            rightHand to rightAlarmSamples,
            leftHand to leftAlarmSamples,
        )
        for ((hand, samples) in pairs) {
            if (hand == null || !isValidHand(hand) || !isOpenPalm(hand) || !isInForwardFov(head, hand, 0.40f)) {
                samples.clear()
                continue
            }
            samples.addLast(MotionSample(timestampMs, hand.palm))
            while (samples.isNotEmpty() && timestampMs - samples.first().timestampMs > SWIPE_WINDOW_MS) {
                samples.removeFirst()
            }
            if (samples.size < SWIPE_MIN_SAMPLES) continue
            val oldest = samples.first()
            val latest = samples.last()
            val dtMs = latest.timestampMs - oldest.timestampMs
            if (dtMs < SWIPE_MIN_OPEN_MS) continue

            val delta = latest.position - oldest.position
            val (rightFlat, _) = horizontalBasis(head)
            val dx = abs(delta.dot(rightFlat))
            val dy = delta.y
            val absDy = abs(dy)
            val palmNormal = computePalmNormal(hand)

            val isHorizontalWave = dx >= SWIPE_ALARM_MIN_DIST_M && dx > 1.4f * absDy
            val isDownwardPat = dy <= -ALARM_DOWN_PAT_DIST_M && absDy > 1.4f * dx && palmNormal.y < -0.20f
            if (isHorizontalWave || isDownwardPat) {
                return HandGestureAction.SilenceAlarm(firstTimerId, "隔空挥停")
            }
        }
        return null
    }

    private fun updateThumbsUpHold(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
    ): Pair<HandGestureAction.NextStep?, GesturePrimingState> {
        val headUp = head.up.normalized()
        val chosenHand = when {
            rightHand != null &&
                isValidHand(rightHand) &&
                isInForwardFov(head, rightHand, 0.45f) &&
                isThumbsUpPose(rightHand, headUp) -> rightHand
            !isPalmHudOpen &&
                leftHand != null &&
                isValidHand(leftHand) &&
                isInForwardFov(head, leftHand, 0.45f) &&
                isThumbsUpPose(leftHand, headUp) -> leftHand
            else -> null
        }

        if (chosenHand == null) {
            clearThumbsUp()
            return null to GesturePrimingState()
        }

        val prevTime = thumbsPrevTimestampMs
        val prevPos = thumbsPrevPalmPos
        val sameHand = thumbsHoldIsLeft == chosenHand.isLeft
        if (!sameHand || prevTime == null || prevPos == null) {
            thumbsHoldStartMs = timestampMs
            thumbsHoldIsLeft = chosenHand.isLeft
            thumbsPrevTimestampMs = timestampMs
            thumbsPrevPalmPos = chosenHand.palm
            return null to GesturePrimingState()
        }

        val dtSec = ((timestampMs - prevTime).coerceAtLeast(1L)) / 1000f
        val speed = chosenHand.palm.distanceTo(prevPos) / dtSec
        thumbsPrevTimestampMs = timestampMs
        thumbsPrevPalmPos = chosenHand.palm

        if (speed >= THUMBS_UP_MAX_SPEED_MPS) {
            // Unsteady / moving hand (e.g. tossing wok or shaking): reset hold timer
            thumbsHoldStartMs = timestampMs
            return null to GesturePrimingState()
        }

        val start = thumbsHoldStartMs ?: timestampMs.also { thumbsHoldStartMs = it }
        val elapsed = (timestampMs - start).coerceAtLeast(0L)
        if (elapsed >= THUMBS_UP_HOLD_MS) {
            clearThumbsUp()
            return HandGestureAction.NextStep("竖大拇指") to GesturePrimingState()
        }

        val priming = if (elapsed >= 90L) {
            val progress = (elapsed.toFloat() / THUMBS_UP_HOLD_MS.toFloat()).coerceIn(0f, 1f)
            GesturePrimingState(
                kind = GesturePrimingKind.THUMBS_UP_NEXT,
                label = "竖大拇指 · 保持下一步",
                progress = progress,
            )
        } else {
            GesturePrimingState()
        }
        return null to priming
    }

    private fun checkOpenPalmHorizontalSwipe(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
    ): HandGestureAction? {
        val (rightFlat, forwardFlat) = horizontalBasis(head)
        val candidates = listOf(
            rightHand to rightSwipeSamples,
            leftHand to leftSwipeSamples,
        )

        for ((hand, samples) in candidates) {
            val validForSwipe = hand != null &&
                !(hand.isLeft && isPalmHudOpen) &&
                isValidHand(hand) &&
                hand.palm.y >= head.position.y - 0.44f &&
                isInForwardFov(head, hand, 0.48f) &&
                isOpenPalm(hand) &&
                computePalmNormal(hand).y > -0.45f

            if (!validForSwipe) {
                samples.clear()
                continue
            }

            samples.addLast(MotionSample(timestampMs, hand!!.palm))
            while (samples.isNotEmpty() && timestampMs - samples.first().timestampMs > SWIPE_WINDOW_MS) {
                samples.removeFirst()
            }
            if (samples.size < SWIPE_MIN_SAMPLES) continue

            val oldest = samples.first()
            val latest = samples.last()
            val dtMs = latest.timestampMs - oldest.timestampMs
            if (dtMs < SWIPE_MIN_OPEN_MS) continue

            val delta = latest.position - oldest.position
            val dx = delta.dot(rightFlat)
            val absDx = abs(dx)
            val absDy = abs(delta.y)
            val absDz = abs(delta.dot(forwardFlat))
            val speed = absDx / (dtMs / 1000f)

            if (
                absDx >= SWIPE_STEP_MIN_DIST_M &&
                speed >= SWIPE_MIN_SPEED_MPS &&
                absDx >= 1.8f * absDy &&
                absDx >= 1.6f * absDz
            ) {
                return if (dx < 0f) {
                    HandGestureAction.NextStep("隔空左挥")
                } else {
                    HandGestureAction.PrevStep("隔空右挥")
                }
            }
        }
        return null
    }

    private fun isInForwardFov(
        head: HeadPoseSnapshot,
        hand: HandSkeletonSnapshot,
        minForwardDot: Float,
    ): Boolean {
        val dist = head.position.distanceTo(hand.palm)
        if (dist !in 0.20f..0.75f) return false
        val dir = (hand.palm - head.position).normalized()
        return dir.dot(head.forward.normalized()) > minForwardDot
    }

    private fun horizontalBasis(head: HeadPoseSnapshot): Pair<Vec3, Vec3> {
        val flatRightRaw = Vec3(head.right.x, 0f, head.right.z)
        val rightFlat = if (flatRightRaw.length() > 1e-4f) flatRightRaw.normalized() else Vec3(1f, 0f, 0f)
        val flatForwardRaw = Vec3(head.forward.x, 0f, head.forward.z)
        val forwardFlat = if (flatForwardRaw.length() > 1e-4f) flatForwardRaw.normalized() else Vec3(0f, 0f, -1f)
        return rightFlat to forwardFlat
    }

    fun isValidHand(hand: HandSkeletonSnapshot): Boolean {
        if (hand.wrist.length() <= 0.001f || hand.palm.length() <= 0.001f) return false
        val palmLength = hand.wrist.distanceTo(hand.middleProximal)
        return palmLength in 0.045f..0.22f
    }

    fun computePalmNormal(hand: HandSkeletonSnapshot): Vec3 {
        val fingerAxis = (hand.middleProximal - hand.wrist).normalized()
        val knuckleAxis = (hand.littleProximal - hand.indexProximal).normalized()
        val raw = if (hand.isLeft) {
            knuckleAxis cross fingerAxis
        } else {
            fingerAxis cross knuckleAxis
        }
        return raw.normalized()
    }

    private fun isFingerExtended(wrist: Vec3, palm: Vec3, proximal: Vec3, tip: Vec3): Boolean =
        tip.distanceTo(wrist) > proximal.distanceTo(wrist) * 1.24f && tip.distanceTo(palm) > 0.060f

    private fun isFingerCurled(wrist: Vec3, palm: Vec3, proximal: Vec3, tip: Vec3): Boolean =
        tip.distanceTo(wrist) < proximal.distanceTo(wrist) * 1.18f || tip.distanceTo(palm) < 0.062f

    fun isOpenPalm(hand: HandSkeletonSnapshot): Boolean {
        if (hand.pinchValue >= 0.45f) return false
        var extendedCount = 0
        if (isFingerExtended(hand.wrist, hand.palm, hand.indexProximal, hand.indexTip)) extendedCount++
        if (isFingerExtended(hand.wrist, hand.palm, hand.middleProximal, hand.middleTip)) extendedCount++
        if (isFingerExtended(hand.wrist, hand.palm, hand.ringProximal, hand.ringTip)) extendedCount++
        if (isFingerExtended(hand.wrist, hand.palm, hand.littleProximal, hand.littleTip)) extendedCount++
        return extendedCount >= 3
    }

    fun isThumbsUpPose(hand: HandSkeletonSnapshot, headUp: Vec3): Boolean {
        if (hand.pinchValue >= 0.45f) return false
        val thumbExtended = hand.thumbTip.distanceTo(hand.wrist) > hand.thumbProximal.distanceTo(hand.wrist) * 1.16f
        if (!thumbExtended) return false

        val thumbDir = (hand.thumbTip - hand.thumbProximal).normalized()
        if (thumbDir.dot(headUp.normalized()) <= 0.55f) return false
        if (hand.thumbTip.y <= hand.indexProximal.y + 0.024f) return false

        var curledCount = 0
        if (isFingerCurled(hand.wrist, hand.palm, hand.indexProximal, hand.indexTip)) curledCount++
        if (isFingerCurled(hand.wrist, hand.palm, hand.middleProximal, hand.middleTip)) curledCount++
        if (isFingerCurled(hand.wrist, hand.palm, hand.ringProximal, hand.ringTip)) curledCount++
        if (isFingerCurled(hand.wrist, hand.palm, hand.littleProximal, hand.littleTip)) curledCount++
        return curledCount >= 3
    }
}
