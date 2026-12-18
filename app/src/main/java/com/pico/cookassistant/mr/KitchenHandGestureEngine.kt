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
    PINKY_UP_PREV,
    THUMBS_UP_SILENCE_ALARM,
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
        const val PINKY_UP_HOLD_MS = 550L
        const val ALARM_SILENCE_HOLD_MS = 420L
        const val THUMBS_UP_MAX_SPEED_MPS = 0.35f
        const val GESTURE_COOLDOWN_MS = 1350L
        const val ALARM_COOLDOWN_MS = 1200L
    }

    private var isPalmHudOpen = false
    private var palmHoldStartMs: Long? = null
    private var palmCloseStartMs: Long? = null
    private var smoothedPalmHudPos: Vec3? = null

    private var thumbsHoldStartMs: Long? = null
    private var thumbsHoldIsLeft: Boolean? = null
    private var thumbsPrevTimestampMs: Long? = null
    private var thumbsPrevPalmPos: Vec3? = null

    private var pinkyHoldStartMs: Long? = null
    private var pinkyHoldIsLeft: Boolean? = null
    private var pinkyPrevTimestampMs: Long? = null
    private var pinkyPrevPalmPos: Vec3? = null

    private var cooldownUntilMs = 0L

    fun reset() {
        isPalmHudOpen = false
        palmHoldStartMs = null
        palmCloseStartMs = null
        smoothedPalmHudPos = null
        clearThumbsUp()
        clearPinkyUp()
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
            clearPinkyUp()
            return HandGestureFrameOutput(
                palmHud = palmHud,
                priming = palmPriming,
                action = null,
            )
        }

        // Priority 1: Alarm silence when any kitchen timer is actively ringing (in-place steady Thumbs-Up)
        if (ringingClocks.isNotEmpty()) {
            clearPinkyUp()
            val (alarmAction, alarmPriming) = updateThumbsUpHold(
                timestampMs = timestampMs,
                head = head,
                leftHand = leftHand,
                rightHand = rightHand,
                holdDurationMs = ALARM_SILENCE_HOLD_MS,
                minForwardDot = 0.40f,
                primingKind = GesturePrimingKind.THUMBS_UP_SILENCE_ALARM,
                primingLabel = "竖大拇指 · 停止闹钟",
                onHoldComplete = {
                    HandGestureAction.SilenceAlarm(ringingClocks.first().timerId, "竖大拇指")
                },
            )
            if (alarmAction != null) {
                triggerCooldown(timestampMs, ALARM_COOLDOWN_MS)
                return HandGestureFrameOutput(
                    palmHud = palmHud,
                    priming = GesturePrimingState(),
                    action = alarmAction,
                )
            }
            val combined = if (alarmPriming.kind != GesturePrimingKind.NONE) alarmPriming else palmPriming
            return HandGestureFrameOutput(palmHud = palmHud, priming = combined, action = null)
        }

        // Priority 2: Steady Thumbs-Up hold (550ms) -> Next Step
        val (thumbsAction, thumbsPriming) = updateThumbsUpHold(
            timestampMs = timestampMs,
            head = head,
            leftHand = leftHand,
            rightHand = rightHand,
            holdDurationMs = THUMBS_UP_HOLD_MS,
            minForwardDot = 0.45f,
            primingKind = GesturePrimingKind.THUMBS_UP_NEXT,
            primingLabel = "竖大拇指 · 保持下一步",
            onHoldComplete = { HandGestureAction.NextStep("竖大拇指") },
        )
        if (thumbsAction != null) {
            clearPinkyUp()
            triggerCooldown(timestampMs, GESTURE_COOLDOWN_MS)
            return HandGestureFrameOutput(
                palmHud = palmHud,
                priming = GesturePrimingState(),
                action = thumbsAction,
            )
        }

        // Priority 3: Steady Pinky-Up hold (550ms) -> Previous Step
        val (pinkyAction, pinkyPriming) = updatePinkyUpHold(timestampMs, head, leftHand, rightHand)
        if (pinkyAction != null) {
            clearThumbsUp()
            triggerCooldown(timestampMs, GESTURE_COOLDOWN_MS)
            return HandGestureFrameOutput(
                palmHud = palmHud,
                priming = GesturePrimingState(),
                action = pinkyAction,
            )
        }

        val combinedPriming = when {
            thumbsPriming.kind != GesturePrimingKind.NONE -> thumbsPriming
            pinkyPriming.kind != GesturePrimingKind.NONE -> pinkyPriming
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
        clearThumbsUp()
        clearPinkyUp()
    }

    private fun clearThumbsUp() {
        thumbsHoldStartMs = null
        thumbsHoldIsLeft = null
        thumbsPrevTimestampMs = null
        thumbsPrevPalmPos = null
    }

    private fun clearPinkyUp() {
        pinkyHoldStartMs = null
        pinkyHoldIsLeft = null
        pinkyPrevTimestampMs = null
        pinkyPrevPalmPos = null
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

    private fun <T : HandGestureAction> updateThumbsUpHold(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
        holdDurationMs: Long,
        minForwardDot: Float,
        primingKind: GesturePrimingKind,
        primingLabel: String,
        onHoldComplete: () -> T,
    ): Pair<T?, GesturePrimingState> {
        val headUp = head.up.normalized()
        val chosenHand = when {
            rightHand != null &&
                isValidHand(rightHand) &&
                isInForwardFov(head, rightHand, minForwardDot) &&
                isThumbsUpPose(rightHand, headUp) -> rightHand
            !isPalmHudOpen &&
                leftHand != null &&
                isValidHand(leftHand) &&
                isInForwardFov(head, leftHand, minForwardDot) &&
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
            thumbsHoldStartMs = timestampMs
            return null to GesturePrimingState()
        }

        val start = thumbsHoldStartMs ?: timestampMs.also { thumbsHoldStartMs = it }
        val elapsed = (timestampMs - start).coerceAtLeast(0L)
        if (elapsed >= holdDurationMs) {
            clearThumbsUp()
            return onHoldComplete() to GesturePrimingState()
        }

        val priming = if (elapsed >= 80L) {
            val progress = (elapsed.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
            GesturePrimingState(
                kind = primingKind,
                label = primingLabel,
                progress = progress,
            )
        } else {
            GesturePrimingState()
        }
        return null to priming
    }

    private fun updatePinkyUpHold(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
    ): Pair<HandGestureAction.PrevStep?, GesturePrimingState> {
        val headUp = head.up.normalized()
        val chosenHand = when {
            rightHand != null &&
                isValidHand(rightHand) &&
                isInForwardFov(head, rightHand, 0.45f) &&
                isPinkyUpPose(rightHand, headUp) -> rightHand
            !isPalmHudOpen &&
                leftHand != null &&
                isValidHand(leftHand) &&
                isInForwardFov(head, leftHand, 0.45f) &&
                isPinkyUpPose(leftHand, headUp) -> leftHand
            else -> null
        }

        if (chosenHand == null) {
            clearPinkyUp()
            return null to GesturePrimingState()
        }

        val prevTime = pinkyPrevTimestampMs
        val prevPos = pinkyPrevPalmPos
        val sameHand = pinkyHoldIsLeft == chosenHand.isLeft
        if (!sameHand || prevTime == null || prevPos == null) {
            pinkyHoldStartMs = timestampMs
            pinkyHoldIsLeft = chosenHand.isLeft
            pinkyPrevTimestampMs = timestampMs
            pinkyPrevPalmPos = chosenHand.palm
            return null to GesturePrimingState()
        }

        val dtSec = ((timestampMs - prevTime).coerceAtLeast(1L)) / 1000f
        val speed = chosenHand.palm.distanceTo(prevPos) / dtSec
        pinkyPrevTimestampMs = timestampMs
        pinkyPrevPalmPos = chosenHand.palm

        if (speed >= THUMBS_UP_MAX_SPEED_MPS) {
            pinkyHoldStartMs = timestampMs
            return null to GesturePrimingState()
        }

        val start = pinkyHoldStartMs ?: timestampMs.also { pinkyHoldStartMs = it }
        val elapsed = (timestampMs - start).coerceAtLeast(0L)
        if (elapsed >= PINKY_UP_HOLD_MS) {
            clearPinkyUp()
            return HandGestureAction.PrevStep("竖小拇指") to GesturePrimingState()
        }

        val priming = if (elapsed >= 90L) {
            val progress = (elapsed.toFloat() / PINKY_UP_HOLD_MS.toFloat()).coerceIn(0f, 1f)
            GesturePrimingState(
                kind = GesturePrimingKind.PINKY_UP_PREV,
                label = "竖小拇指 · 保持上一步",
                progress = progress,
            )
        } else {
            GesturePrimingState()
        }
        return null to priming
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
        if (hand.thumbTip.y <= hand.littleTip.y + 0.012f) return false
        if (isFingerExtended(hand.wrist, hand.palm, hand.littleProximal, hand.littleTip)) return false

        var curledCount = 0
        if (isFingerCurled(hand.wrist, hand.palm, hand.indexProximal, hand.indexTip)) curledCount++
        if (isFingerCurled(hand.wrist, hand.palm, hand.middleProximal, hand.middleTip)) curledCount++
        if (isFingerCurled(hand.wrist, hand.palm, hand.ringProximal, hand.ringTip)) curledCount++
        if (isFingerCurled(hand.wrist, hand.palm, hand.littleProximal, hand.littleTip)) curledCount++
        return curledCount >= 3
    }

    fun isPinkyUpPose(hand: HandSkeletonSnapshot, headUp: Vec3): Boolean {
        if (hand.pinchValue >= 0.45f) return false
        val pinkyExtended = hand.littleTip.distanceTo(hand.wrist) > hand.littleProximal.distanceTo(hand.wrist) * 1.16f &&
            hand.littleTip.distanceTo(hand.littleProximal) >= 0.030f
        if (!pinkyExtended) return false

        val pinkyDir = (hand.littleTip - hand.littleProximal).normalized()
        if (pinkyDir.dot(headUp.normalized()) <= 0.50f) return false
        if (hand.littleTip.y <= hand.ringProximal.y + 0.018f) return false

        if (!isFingerCurled(hand.wrist, hand.palm, hand.indexProximal, hand.indexTip)) return false
        if (!isFingerCurled(hand.wrist, hand.palm, hand.middleProximal, hand.middleTip)) return false

        val ringAccepted = isFingerCurled(hand.wrist, hand.palm, hand.ringProximal, hand.ringTip) ||
            (
                !isFingerExtended(hand.wrist, hand.palm, hand.ringProximal, hand.ringTip) &&
                    hand.littleTip.y > hand.ringTip.y + 0.016f
                )
        if (!ringAccepted) return false

        // Exclude raised thumb / "shaka" so Thumbs-Up and Pinky-Up stay unambiguous
        val thumbDir = (hand.thumbTip - hand.thumbProximal).normalized()
        if (thumbDir.dot(headUp.normalized()) > 0.52f && hand.thumbTip.y >= hand.littleTip.y - 0.010f) {
            return false
        }
        return true
    }
}
