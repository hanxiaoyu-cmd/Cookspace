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
    WRIST_TIMER_HUD,
    RIGHT_THUMBS_UP_NEXT,
    LEFT_THUMBS_UP_PREV,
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
    val isLeftWrist: Boolean = true,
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
 * Pure-JVM anti-false-trigger hand gesture & wrist-glance timer HUD state machine for kitchen MR.
 * - Right hand steady Thumbs-Up -> Next Step
 * - Left hand steady Thumbs-Up -> Previous Step
 * - Ringing alarm active -> either hand steady Thumbs-Up silences alarm in place
 * - Raise wrist into gaze (watch-checking dorsal glance or inner-wrist glance) -> Adjustable Wrist Timer HUD
 */
class KitchenHandGestureEngine {
    companion object {
        const val WRIST_HOLD_OPEN_MS = 300L
        const val WRIST_FAST_CLOSE_GRACE_MS = 340L
        const val WRIST_OCCLUSION_GRACE_MS = 1100L
        const val WRIST_INTERACTION_KEEPALIVE_MS = 2400L
        const val WRIST_OPEN_MAX_SPEED_MPS = 0.65f

        const val THUMBS_UP_HOLD_MS = 400L
        const val ALARM_SILENCE_HOLD_MS = 420L
        const val THUMBS_UP_MAX_SPEED_MPS = 0.50f
        const val GESTURE_COOLDOWN_MS = 1300L
        const val ALARM_COOLDOWN_MS = 1200L

        private val WORLD_UP = Vec3(0f, 1f, 0f)
    }

    private var isWristHudOpen = false
    private var activeWristIsLeft = true
    private var wristHoldStartMs: Long? = null
    private var wristHoldIsLeft: Boolean? = null
    private var wristPrevTimestampMs: Long? = null
    private var wristPrevPos: Vec3? = null
    private var wristSmoothedSpeedMps = 0f
    private var wristCloseStartMs: Long? = null
    private var smoothedWristHudPos: Vec3? = null

    @Volatile
    private var wristInteractionKeepAliveUntilMs = 0L

    private var thumbsHoldStartMs: Long? = null
    private var thumbsHoldIsLeft: Boolean? = null
    private var thumbsPrevTimestampMs: Long? = null
    private var thumbsPrevPalmPos: Vec3? = null
    private var thumbsSmoothedSpeedMps = 0f

    private var cooldownUntilMs = 0L

    fun reset() {
        clearWristHudState()
        wristInteractionKeepAliveUntilMs = 0L
        clearThumbsUp()
        cooldownUntilMs = 0L
    }

    /**
     * Extends wrist-HUD keep-alive when the opposite hand taps buttons or slides adjustments on it,
     * preventing accidental dismissal while the adjusting hand temporarily occludes the wrist skeleton.
     */
    fun notifyWristHudInteraction(timestampMs: Long) {
        wristInteractionKeepAliveUntilMs = timestampMs + WRIST_INTERACTION_KEEPALIVE_MS
        if (isWristHudOpen) {
            wristCloseStartMs = null
        }
    }

    fun update(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
        ringingClocks: List<RingingClockTarget>,
    ): HandGestureFrameOutput {
        val (wristHud, wristPriming) = updateWristTimerHud(timestampMs, head, leftHand, rightHand)

        if (timestampMs < cooldownUntilMs) {
            clearThumbsUp()
            return HandGestureFrameOutput(
                palmHud = wristHud,
                priming = wristPriming,
                action = null,
            )
        }

        // Priority 1: Alarm silence when any kitchen timer is actively ringing (in-place steady Thumbs-Up)
        if (ringingClocks.isNotEmpty()) {
            val (alarmAction, alarmPriming) = updateAlarmSilenceThumbsUp(
                timestampMs = timestampMs,
                head = head,
                leftHand = leftHand,
                rightHand = rightHand,
                ringingTimerId = ringingClocks.first().timerId,
            )
            if (alarmAction != null) {
                triggerCooldown(timestampMs, ALARM_COOLDOWN_MS)
                return HandGestureFrameOutput(
                    palmHud = wristHud,
                    priming = GesturePrimingState(),
                    action = alarmAction,
                )
            }
            val combined = if (alarmPriming.kind != GesturePrimingKind.NONE) alarmPriming else wristPriming
            return HandGestureFrameOutput(palmHud = wristHud, priming = combined, action = null)
        }

        // Priority 2: Right Thumbs-Up -> Next Step; Left Thumbs-Up -> Previous Step
        val (stepAction, stepPriming) = updateDirectionalThumbsUp(
            timestampMs = timestampMs,
            head = head,
            leftHand = leftHand,
            rightHand = rightHand,
        )
        if (stepAction != null) {
            triggerCooldown(timestampMs, GESTURE_COOLDOWN_MS)
            return HandGestureFrameOutput(
                palmHud = wristHud,
                priming = GesturePrimingState(),
                action = stepAction,
            )
        }

        val combinedPriming = if (stepPriming.kind != GesturePrimingKind.NONE) stepPriming else wristPriming
        return HandGestureFrameOutput(
            palmHud = wristHud,
            priming = combinedPriming,
            action = null,
        )
    }

    private fun triggerCooldown(timestampMs: Long, durationMs: Long) {
        cooldownUntilMs = timestampMs + durationMs
        clearThumbsUp()
    }

    private fun clearWristHudState() {
        isWristHudOpen = false
        activeWristIsLeft = true
        clearWristPriming()
        wristCloseStartMs = null
        smoothedWristHudPos = null
    }

    private fun clearWristPriming() {
        wristHoldStartMs = null
        wristHoldIsLeft = null
        wristPrevTimestampMs = null
        wristPrevPos = null
        wristSmoothedSpeedMps = 0f
    }

    private fun clearThumbsUp() {
        thumbsHoldStartMs = null
        thumbsHoldIsLeft = null
        thumbsPrevTimestampMs = null
        thumbsPrevPalmPos = null
        thumbsSmoothedSpeedMps = 0f
    }

    private fun updateSmoothedSpeed(
        prevSmoothed: Float,
        deltaDistM: Float,
        dtSec: Float,
    ): Float {
        // Ignore sub-8mm single-frame optical tracking jitter spikes
        val rawSpeed = if (deltaDistM < 0.008f) 0f else deltaDistM / dtSec
        return prevSmoothed * 0.62f + rawSpeed * 0.38f
    }

    private fun isHandInThumbsUp(head: HeadPoseSnapshot, hand: HandSkeletonSnapshot?): Boolean =
        hand != null && isValidHand(hand) && isThumbsUpPose(hand, head.up)

    private fun updateWristTimerHud(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
    ): Pair<PalmHudTransform, GesturePrimingState> {
        var priming = GesturePrimingState()

        if (!isWristHudOpen) {
            val leftCandidate = leftHand?.takeIf { isLookingAtWrist(head, it, currentlyOpen = false) }
            val rightCandidate = rightHand?.takeIf { isLookingAtWrist(head, it, currentlyOpen = false) }
            val candidate = when {
                leftCandidate != null && rightCandidate != null -> {
                    val headFwd = head.forward.normalized()
                    val leftGaze = (leftCandidate.wrist - head.position).normalized().dot(headFwd)
                    val rightGaze = (rightCandidate.wrist - head.position).normalized().dot(headFwd)
                    if (leftGaze >= rightGaze) leftCandidate else rightCandidate
                }
                leftCandidate != null -> leftCandidate
                rightCandidate != null -> rightCandidate
                else -> null
            }

            if (candidate == null) {
                clearWristPriming()
                return PalmHudTransform(visible = false) to GesturePrimingState()
            }

            val prevTime = wristPrevTimestampMs
            val prevPos = wristPrevPos
            if (wristHoldIsLeft != candidate.isLeft || prevTime == null || prevPos == null) {
                wristHoldStartMs = timestampMs
                wristHoldIsLeft = candidate.isLeft
                wristPrevTimestampMs = timestampMs
                wristPrevPos = candidate.wrist
                wristSmoothedSpeedMps = 0f
                return PalmHudTransform(visible = false) to GesturePrimingState()
            }

            val dtSec = ((timestampMs - prevTime).coerceAtLeast(1L)) / 1000f
            val deltaDist = candidate.wrist.distanceTo(prevPos)
            val smoothed = updateSmoothedSpeed(wristSmoothedSpeedMps, deltaDist, dtSec)
            wristSmoothedSpeedMps = smoothed
            wristPrevTimestampMs = timestampMs
            wristPrevPos = candidate.wrist

            if (smoothed >= WRIST_OPEN_MAX_SPEED_MPS) {
                wristHoldStartMs = timestampMs
                return PalmHudTransform(visible = false) to GesturePrimingState()
            }

            val start = wristHoldStartMs ?: timestampMs.also { wristHoldStartMs = it }
            val elapsed = (timestampMs - start).coerceAtLeast(0L)
            if (elapsed >= WRIST_HOLD_OPEN_MS) {
                isWristHudOpen = true
                activeWristIsLeft = candidate.isLeft
                clearWristPriming()
                wristCloseStartMs = null
                smoothedWristHudPos = computeRawWristHudPos(head, candidate)
            } else {
                if (elapsed >= 60L) {
                    val progress = (elapsed.toFloat() / WRIST_HOLD_OPEN_MS.toFloat()).coerceIn(0f, 1f)
                    priming = GesturePrimingState(
                        kind = GesturePrimingKind.WRIST_TIMER_HUD,
                        label = "抬腕看表 · 展开计时器",
                        progress = progress,
                    )
                }
                return PalmHudTransform(visible = false) to priming
            }
        } else {
            val trackedHand = if (activeWristIsLeft) leftHand else rightHand
            if (timestampMs >= wristInteractionKeepAliveUntilMs && isHandInThumbsUp(head, trackedHand)) {
                clearWristHudState()
                return PalmHudTransform(visible = false) to GesturePrimingState()
            }
            val candidateValid = trackedHand != null && isLookingAtWrist(head, trackedHand, currentlyOpen = true)
            if (candidateValid) {
                wristCloseStartMs = null
                val target = computeRawWristHudPos(head, trackedHand!!)
                val prev = smoothedWristHudPos
                smoothedWristHudPos = when {
                    prev == null -> target
                    prev.distanceTo(target) < 0.0025f -> prev
                    else -> prev * 0.76f + target * 0.24f
                }
            } else {
                val hudPos = smoothedWristHudPos
                val headFwd = head.forward.normalized()
                val lookingAtHud = hudPos != null && ((hudPos - head.position).normalized()).dot(headFwd) > 0.20f
                val armDropped = trackedHand != null &&
                    isValidHand(trackedHand) &&
                    trackedHand.wrist.y < head.position.y - 0.56f

                if (!armDropped && lookingAtHud && timestampMs < wristInteractionKeepAliveUntilMs) {
                    wristCloseStartMs = null
                } else {
                    val graceMs = if (!armDropped && lookingAtHud) {
                        WRIST_OCCLUSION_GRACE_MS
                    } else {
                        WRIST_FAST_CLOSE_GRACE_MS
                    }
                    val closeStart = wristCloseStartMs ?: timestampMs.also { wristCloseStartMs = it }
                    if (timestampMs - closeStart >= graceMs) {
                        clearWristHudState()
                        return PalmHudTransform(visible = false) to GesturePrimingState()
                    }
                }
            }
        }

        val currentPos = smoothedWristHudPos ?: return PalmHudTransform(visible = false) to priming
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
            isLeftWrist = activeWristIsLeft,
        ) to GesturePrimingState()
    }

    private fun computeRawWristHudPos(head: HeadPoseSnapshot, hand: HandSkeletonSnapshot): Vec3 {
        val anchor = hand.wrist * 0.60f + hand.palm * 0.40f
        var rawPos = anchor + WORLD_UP * 0.095f
        val fromHead = rawPos - head.position
        val dist = fromHead.length()
        if (dist in 1e-4f..0.35f) {
            rawPos = head.position + fromHead.normalized() * 0.35f
        } else if (dist <= 1e-4f) {
            rawPos = head.position + head.forward.normalized() * 0.35f
        }
        return rawPos
    }

    fun isLookingAtWrist(
        head: HeadPoseSnapshot,
        hand: HandSkeletonSnapshot,
        currentlyOpen: Boolean,
    ): Boolean {
        if (!isValidHand(hand)) return false
        if (isThumbsUpPose(hand, head.up)) return false
        if (!currentlyOpen && (hand.thumbTip.distanceTo(hand.indexTip) < 0.030f || hand.pinchValue >= 0.55f)) {
            return false
        }

        val dist = head.position.distanceTo(hand.wrist)
        val distRange = if (currentlyOpen) 0.13f..0.60f else 0.15f..0.52f
        if (dist !in distRange) return false

        val minHeightOffset = if (currentlyOpen) -0.46f else -0.38f
        if (hand.wrist.y < head.position.y + minHeightOffset) return false

        val fromHeadDir = (hand.wrist - head.position).normalized()
        val minGazeDot = if (currentlyOpen) 0.28f else 0.50f
        if (fromHeadDir.dot(head.forward.normalized()) <= minGazeDot) return false

        val wristToHeadDir = (head.position - hand.wrist).normalized()
        val headRight = head.right.normalized()
        val fingerAxis = (hand.middleProximal - hand.wrist).normalized()
        val palmNormal = computePalmNormal(hand)

        // Case A: Transverse Watch-Check Forearm (dorsal OR inner wrist facing eyes)
        val inwardLateral = if (hand.isLeft) fingerAxis.dot(headRight) else -fingerAxis.dot(headRight)
        val minInward = if (currentlyOpen) 0.12f else 0.26f
        val maxFingerToHeadDot = if (currentlyOpen) 0.80f else 0.68f
        val minSurfaceDot = if (currentlyOpen) 0.16f else 0.26f
        val isTransverseWatchGlance =
            inwardLateral >= minInward &&
                abs(fingerAxis.dot(wristToHeadDir)) < maxFingerToHeadDot &&
                abs(palmNormal.dot(wristToHeadDir)) > minSurfaceDot

        // Case B: Raised Open-Palm / Inner-Wrist Glance facing viewer
        val minOpenPalmHeight = if (currentlyOpen) -0.42f else -0.34f
        val minPalmDot = if (currentlyOpen) 0.25f else 0.48f
        val isOpenPalmWristGlance =
            hand.wrist.y >= head.position.y + minOpenPalmHeight &&
                isOpenPalm(hand) &&
                palmNormal.dot(wristToHeadDir) > minPalmDot

        return isTransverseWatchGlance || isOpenPalmWristGlance
    }

    private fun updateAlarmSilenceThumbsUp(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
        ringingTimerId: String,
    ): Pair<HandGestureAction.SilenceAlarm?, GesturePrimingState> {
        val headUp = head.up.normalized()
        val rightValid = rightHand != null &&
            isValidHand(rightHand) &&
            isInForwardFov(head, rightHand, 0.18f) &&
            isThumbsUpPose(rightHand, headUp)
        val leftValid = leftHand != null &&
            isValidHand(leftHand) &&
            isInForwardFov(head, leftHand, 0.18f) &&
            isThumbsUpPose(leftHand, headUp)

        val chosenHand = when {
            rightValid -> rightHand
            leftValid -> leftHand
            else -> null
        } ?: run {
            clearThumbsUp()
            return null to GesturePrimingState()
        }

        val handLabel = if (chosenHand.isLeft) "左手大拇指" else "右手大拇指"
        return evaluateSteadyThumbsHold(
            timestampMs = timestampMs,
            chosenHand = chosenHand,
            holdDurationMs = ALARM_SILENCE_HOLD_MS,
            primingKind = GesturePrimingKind.THUMBS_UP_SILENCE_ALARM,
            primingLabel = "竖大拇指 · 停止闹钟",
        ) {
            HandGestureAction.SilenceAlarm(ringingTimerId, handLabel)
        }
    }

    private fun updateDirectionalThumbsUp(
        timestampMs: Long,
        head: HeadPoseSnapshot,
        leftHand: HandSkeletonSnapshot?,
        rightHand: HandSkeletonSnapshot?,
    ): Pair<HandGestureAction?, GesturePrimingState> {
        val headUp = head.up.normalized()
        val rightValid = rightHand != null &&
            isValidHand(rightHand) &&
            isInForwardFov(head, rightHand, 0.18f) &&
            isThumbsUpPose(rightHand, headUp)
        val leftValid = leftHand != null &&
            isValidHand(leftHand) &&
            isInForwardFov(head, leftHand, 0.18f) &&
            isThumbsUpPose(leftHand, headUp)

        if (rightValid && leftValid) {
            clearThumbsUp()
            return null to GesturePrimingState()
        }

        return when {
            rightValid -> evaluateSteadyThumbsHold(
                timestampMs = timestampMs,
                chosenHand = rightHand!!,
                holdDurationMs = THUMBS_UP_HOLD_MS,
                primingKind = GesturePrimingKind.RIGHT_THUMBS_UP_NEXT,
                primingLabel = "右手大拇指 · 下一步",
            ) {
                HandGestureAction.NextStep("右手大拇指")
            }
            leftValid -> evaluateSteadyThumbsHold(
                timestampMs = timestampMs,
                chosenHand = leftHand!!,
                holdDurationMs = THUMBS_UP_HOLD_MS,
                primingKind = GesturePrimingKind.LEFT_THUMBS_UP_PREV,
                primingLabel = "左手大拇指 · 上一步",
            ) {
                HandGestureAction.PrevStep("左手大拇指")
            }
            else -> {
                clearThumbsUp()
                null to GesturePrimingState()
            }
        }
    }

    private fun <T : HandGestureAction> evaluateSteadyThumbsHold(
        timestampMs: Long,
        chosenHand: HandSkeletonSnapshot,
        holdDurationMs: Long,
        primingKind: GesturePrimingKind,
        primingLabel: String,
        onHoldComplete: () -> T,
    ): Pair<T?, GesturePrimingState> {
        val prevTime = thumbsPrevTimestampMs
        val prevPos = thumbsPrevPalmPos
        val sameHand = thumbsHoldIsLeft == chosenHand.isLeft
        if (!sameHand || prevTime == null || prevPos == null) {
            thumbsHoldStartMs = timestampMs
            thumbsHoldIsLeft = chosenHand.isLeft
            thumbsPrevTimestampMs = timestampMs
            thumbsPrevPalmPos = chosenHand.palm
            thumbsSmoothedSpeedMps = 0f
            return null to GesturePrimingState()
        }

        val dtSec = ((timestampMs - prevTime).coerceAtLeast(1L)) / 1000f
        val deltaDist = chosenHand.palm.distanceTo(prevPos)
        val smoothed = updateSmoothedSpeed(thumbsSmoothedSpeedMps, deltaDist, dtSec)
        thumbsSmoothedSpeedMps = smoothed
        thumbsPrevTimestampMs = timestampMs
        thumbsPrevPalmPos = chosenHand.palm

        if (smoothed >= THUMBS_UP_MAX_SPEED_MPS) {
            thumbsHoldStartMs = timestampMs
            return null to GesturePrimingState()
        }

        val start = thumbsHoldStartMs ?: timestampMs.also { thumbsHoldStartMs = it }
        val elapsed = (timestampMs - start).coerceAtLeast(0L)
        if (elapsed >= holdDurationMs) {
            clearThumbsUp()
            return onHoldComplete() to GesturePrimingState()
        }

        val priming = if (elapsed >= 60L) {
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

    private fun isInForwardFov(
        head: HeadPoseSnapshot,
        hand: HandSkeletonSnapshot,
        minForwardDot: Float,
    ): Boolean {
        val dist = head.position.distanceTo(hand.palm)
        if (dist !in 0.15f..0.85f) return false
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
        tip.distanceTo(wrist) < proximal.distanceTo(wrist) * 1.34f || tip.distanceTo(palm) < 0.076f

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
        val thumbIndexDist = hand.thumbTip.distanceTo(hand.indexTip)
        if (thumbIndexDist < 0.032f || (hand.pinchValue >= 0.72f && thumbIndexDist < 0.044f)) return false
        if (isOpenPalm(hand)) return false

        val thumbExtended =
            hand.thumbTip.distanceTo(hand.wrist) > hand.thumbProximal.distanceTo(hand.wrist) * 1.08f
        if (!thumbExtended) return false

        val headUpNorm = headUp.normalized()
        val thumbDir = (hand.thumbTip - hand.thumbProximal).normalized()
        val thumbTipDir = (hand.thumbTip - hand.thumbDistal).normalized()
        val worldBest = maxOf(thumbDir.dot(WORLD_UP), thumbTipDir.dot(WORLD_UP))
        val headBest = maxOf(thumbDir.dot(headUpNorm), thumbTipDir.dot(headUpNorm))
        if (maxOf(worldBest, headBest) <= 0.36f) return false

        val refUp = if (worldBest >= headBest) WORLD_UP else headUpNorm
        if ((hand.thumbTip - hand.indexProximal).dot(refUp) <= 0.012f) return false
        if ((hand.thumbTip - hand.indexTip).dot(refUp) <= 0.008f) return false
        if ((hand.thumbTip - hand.middleTip).dot(refUp) <= 0.008f) return false

        var curledCount = 0
        if (isFingerCurled(hand.wrist, hand.palm, hand.indexProximal, hand.indexTip)) curledCount++
        if (isFingerCurled(hand.wrist, hand.palm, hand.middleProximal, hand.middleTip)) curledCount++
        if (isFingerCurled(hand.wrist, hand.palm, hand.ringProximal, hand.ringTip)) curledCount++
        if (isFingerCurled(hand.wrist, hand.palm, hand.littleProximal, hand.littleTip)) curledCount++
        return curledCount >= 3
    }
}
