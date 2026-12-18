package com.pico.cookassistant.ui.mr

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.pico.cookassistant.content.MAIN_WINDOW_CONTAINER_ID
import com.pico.cookassistant.data.local.SampleRecipes
import com.pico.cookassistant.domain.StepIngredientMatcher
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.model.StepActivityType
import com.pico.cookassistant.domain.timer.KitchenTimerItem
import com.pico.cookassistant.domain.timer.TimerRiskStatus
import com.pico.cookassistant.mr.DetectedKitchenPlane
import com.pico.cookassistant.mr.GesturePrimingKind
import com.pico.cookassistant.mr.GesturePrimingState
import com.pico.cookassistant.mr.HandGestureAction
import com.pico.cookassistant.mr.HandSkeletonSnapshot
import com.pico.cookassistant.mr.HeadPoseSnapshot
import com.pico.cookassistant.mr.KitchenHandGestureEngine
import com.pico.cookassistant.mr.PalmHudTransform
import com.pico.cookassistant.mr.PlaneSnapEngine
import com.pico.cookassistant.mr.RingingClockTarget
import com.pico.cookassistant.mr.Vec3
import com.pico.cookassistant.ui.CookingSession
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.SavedMrPose
import com.pico.cookassistant.ui.components.CookingCompletionOverlayCard
import com.pico.cookassistant.ui.components.CookingPausedOverlayCard
import com.pico.cookassistant.ui.components.StepVisualCard
import com.pico.cookassistant.ui.screens.IngredientChecklistContent
import com.pico.cookassistant.ui.theme.DishThemeExtractor
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.KitchenRadii
import com.pico.cookassistant.ui.theme.mrGlassSpecularOverlay
import com.pico.cookassistant.ui.theme.mrReadablePanelSurface
import com.pico.cookassistant.ui.theme.mrReadablePill
import com.pico.spatial.core.ecs.AnchorComponent
import com.pico.spatial.core.ecs.AttachmentPanelComponent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.anchor.AnchorTarget
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.base.TrackingState
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneOrientation
import com.pico.spatial.sense.plane.PlaneTrackingManager
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.hand.HandJoint
import com.pico.spatial.tracking.hand.HandPose
import com.pico.spatial.tracking.hand.HandTrackingData
import com.pico.spatial.tracking.hand.HandTrackingProvider
import com.pico.spatial.tracking.hmd.HMDTrackingData
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentControlDefaults
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SymbolicCircularProgressIndicator
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.ToggleableChip
import com.pico.spatial.ui.design.containerCornerRadius
import com.pico.spatial.ui.design.itemContentPadding
import com.pico.spatial.ui.design.textStyle
import com.pico.spatial.ui.foundation.content.AttachmentPanelStyle
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.panelSize
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialScaleGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.hover.spring
import com.pico.spatial.ui.foundation.layout.zOffset
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.geometry.Offset3D
import com.pico.spatial.ui.platform.LocalAudioEffectPlayer
import com.pico.spatial.ui.platform.LocalSpatialContainerStateManager
import com.pico.spatial.ui.platform.Material
import com.pico.spatial.ui.platform.MaterialHighlight
import com.pico.spatial.ui.platform.SpatialSoundEffect
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val MAX_MR_CLOCK_SLOTS = 4
private const val PANEL_ID_HOLO_STEP = "mr-holo-step-panel"
private const val PANEL_ID_FLOATING_VIDEO = "mr-floating-video-panel"
private const val PANEL_ID_CONTROL_DOCK = "mr-control-dock-panel"
private const val PANEL_ID_PALM_HUD = "mr-palm-mini-hud-panel"
private const val PANEL_ID_GESTURE_FEEDBACK = "mr-gesture-feedback-panel"
private const val PERM_HAND_TRACKING = "com.picovr.permission.HAND_TRACKING"
private const val REQ_HAND_TRACKING = 6021

private fun uprightYawQuat(yawRadians: Float): Quat = Quat(Vector3(0f, 1f, 0f), yawRadians)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Vector3.toVec3(): Vec3 = Vec3(x, y, z)

private fun toSkeletonSnapshot(
    pose: HandPose?,
    pinchValue: Float,
    isLeft: Boolean,
): HandSkeletonSnapshot? {
    if (pose == null) return null
    return HandSkeletonSnapshot(
        isLeft = isLeft,
        pinchValue = pinchValue,
        wrist = pose[HandJoint.Index.WRIST].position.toVec3(),
        palm = pose[HandJoint.Index.PALM].position.toVec3(),
        thumbProximal = pose[HandJoint.Index.THUMB_PROXIMAL].position.toVec3(),
        thumbDistal = pose[HandJoint.Index.THUMB_DISTAL].position.toVec3(),
        thumbTip = pose[HandJoint.Index.THUMB_TIP].position.toVec3(),
        indexProximal = pose[HandJoint.Index.INDEX_PROXIMAL].position.toVec3(),
        indexTip = pose[HandJoint.Index.INDEX_TIP].position.toVec3(),
        middleProximal = pose[HandJoint.Index.MIDDLE_PROXIMAL].position.toVec3(),
        middleTip = pose[HandJoint.Index.MIDDLE_TIP].position.toVec3(),
        ringProximal = pose[HandJoint.Index.RING_PROXIMAL].position.toVec3(),
        ringTip = pose[HandJoint.Index.RING_TIP].position.toVec3(),
        littleProximal = pose[HandJoint.Index.LITTLE_PROXIMAL].position.toVec3(),
        littleTip = pose[HandJoint.Index.LITTLE_TIP].position.toVec3(),
    )
}

private class ClockBeaconRig(val slotIndex: Int) {
    val groupRoot = Entity().apply { setName("ClockBeaconSlot_$slotIndex") }
    var grabBarEntity: Entity? = null
    var measuredHeightPx: Int = 0
    var boundTimerId: String? = null
}

private class KitchenMrSceneOwner {
    var pixelDeltaToMetersConverter: ((Offset3D) -> Vector3)? = null
    var workspaceAnchorRoot: Entity? = null
    var stepRigRoot: Entity? = null
    var stepGrabBarEntity: Entity? = null
    var stepWallHaloBar: Entity? = null
    var stepMeasuredHeightPx: Int = 0
    var videoRigRoot: Entity? = null
    var videoGrabBarEntity: Entity? = null
    var videoWallHaloBar: Entity? = null
    var videoMeasuredHeightPx: Int = 0
    var dockRigRoot: Entity? = null
    var palmHudRigRoot: Entity? = null
    var gestureFeedbackRigRoot: Entity? = null
    val clockRigs = Array(MAX_MR_CLOCK_SLOTS) { ClockBeaconRig(it) }

    var planeRefRoot: Entity? = null
    val detectedPlanes = ConcurrentHashMap<String, DetectedKitchenPlane>()

    var mountedWallUuid: String? = null
    var mountedWallArea: Float = 0f
    var mountedLateralOffset: Float = 0f
    var mountedOffsetY: Float = 0f
    var userManuallyDraggedPanel: Boolean = false
    val manuallyMovedClocks = BooleanArray(MAX_MR_CLOCK_SLOTS)

    fun updatePanelGrabOffset(kind: String, heightPx: Int) {
        if (heightPx <= 0) return
        if (kind == "step") stepMeasuredHeightPx = heightPx else videoMeasuredHeightPx = heightPx
        val converter = pixelDeltaToMetersConverter ?: return
        val halfH = abs(converter(Offset3D(0f, heightPx * 0.5f, 0f)).y).coerceIn(0.14f, 0.56f)
        if (kind == "step") {
            stepGrabBarEntity?.components?.get(TransformComponent::class.java)
                ?.setPosition(Vector3(0f, -(halfH + 0.044f), 0.008f))
            stepWallHaloBar?.components?.get(TransformComponent::class.java)
                ?.setPosition(Vector3(0f, halfH + 0.018f, -0.010f))
        } else if (kind == "video") {
            videoGrabBarEntity?.components?.get(TransformComponent::class.java)
                ?.setPosition(Vector3(0f, -(halfH + 0.044f), 0.008f))
            videoWallHaloBar?.components?.get(TransformComponent::class.java)
                ?.setPosition(Vector3(0f, halfH + 0.018f, -0.010f))
        }
    }

    fun updateClockGrabOffset(slot: Int, heightPx: Int) {
        if (heightPx <= 0 || slot !in clockRigs.indices) return
        clockRigs[slot].measuredHeightPx = heightPx
        val converter = pixelDeltaToMetersConverter ?: return
        val halfH = abs(converter(Offset3D(0f, heightPx * 0.5f, 0f)).y).coerceIn(0.036f, 0.28f)
        clockRigs[slot].grabBarEntity?.components?.get(TransformComponent::class.java)
            ?.setPosition(Vector3(0f, -(halfH + 0.034f), 0.008f))
    }

    fun findDraggableRig(hit: Entity?): Pair<String, Entity>? {
        var cur = hit
        while (cur != null) {
            if (cur.id == stepRigRoot?.id) return "step" to stepRigRoot!!
            if (cur.id == videoRigRoot?.id) return "video" to videoRigRoot!!
            if (cur.id == dockRigRoot?.id) return "dock" to dockRigRoot!!
            for (clock in clockRigs) {
                if (cur.id == clock.groupRoot.id) return "clock_${clock.slotIndex}" to clock.groupRoot
            }
            cur = cur.getParent()
        }
        return null
    }

    fun isVideoRigEntity(hit: Entity?): Boolean {
        var cur = hit
        while (cur != null) {
            if (cur.id == videoRigRoot?.id) return true
            cur = cur.getParent()
        }
        return false
    }

    fun applyCornerScaleDelta(kind: String, scaleDelta: Float, state: CookingStateHolder) {
        if (!scaleDelta.isFinite() || abs(scaleDelta) < 0.0002f) return
        if (kind == "video") {
            val prev = state.mrVideoScale
            val nearBound = (prev <= 0.69f && scaleDelta < 0f) || (prev >= 2.31f && scaleDelta > 0f)
            val dampedDelta = if (nearBound) scaleDelta * 0.25f else scaleDelta
            val next = (prev + dampedDelta).coerceIn(0.65f, 2.35f)
            val actualDelta = next - prev
            state.mrVideoScale = next
            videoRigRoot?.components?.get(TransformComponent::class.java)?.apply {
                scaleVector = Vector3(next, next, next)
                val pos = position
                val rightAxis = quaternion.rotateVector(Vector3(1f, 0f, 0f))
                setPosition(
                    Vector3(
                        pos.x + rightAxis.x * actualDelta * 0.16f,
                        pos.y - actualDelta * 0.11f,
                        pos.z + rightAxis.z * actualDelta * 0.16f,
                    ),
                )
            }
            saveRigPose("video", videoRigRoot, next, state.mrVideoWallDocked, userCustomized = true, state = state)
            state.persistMrSavedPoses()
        } else if (kind == "step") {
            val prev = state.mrStepScale
            val nearBound = (prev <= 0.74f && scaleDelta < 0f) || (prev >= 1.81f && scaleDelta > 0f)
            val dampedDelta = if (nearBound) scaleDelta * 0.25f else scaleDelta
            val next = (prev + dampedDelta).coerceIn(0.70f, 1.85f)
            val actualDelta = next - prev
            state.mrStepScale = next
            stepRigRoot?.components?.get(TransformComponent::class.java)?.apply {
                scaleVector = Vector3(next, next, next)
                val pos = position
                val rightAxis = quaternion.rotateVector(Vector3(1f, 0f, 0f))
                setPosition(
                    Vector3(
                        pos.x + rightAxis.x * actualDelta * 0.15f,
                        pos.y - actualDelta * 0.14f,
                        pos.z + rightAxis.z * actualDelta * 0.15f,
                    ),
                )
            }
            saveRigPose("step", stepRigRoot, next, state.mrStepWallDocked, userCustomized = true, state = state)
            state.persistMrSavedPoses()
        }
    }

    private fun saveRigPose(
        key: String,
        rig: Entity?,
        scale: Float,
        docked: Boolean,
        userCustomized: Boolean,
        state: CookingStateHolder,
    ) {
        val t = rig?.components?.get(TransformComponent::class.java) ?: return
        state.mrSavedPoses[key] = SavedMrPose(
            x = t.position.x,
            y = t.position.y,
            z = t.position.z,
            yawDegrees = t.eulerAngles.yaw,
            scale = scale,
            dockedToSurface = docked,
            userCustomized = userCustomized,
        )
    }

    fun saveAllPoses(state: CookingStateHolder) {
        saveRigPose("step", stepRigRoot, state.mrStepScale, state.mrStepWallDocked, userManuallyDraggedPanel, state)
        saveRigPose("video", videoRigRoot, state.mrVideoScale, state.mrVideoWallDocked, userManuallyDraggedPanel, state)
        saveRigPose("dock", dockRigRoot, 1.0f, state.mrStepWallDocked || state.mrVideoWallDocked, userManuallyDraggedPanel, state)
        clockRigs.forEachIndexed { idx, clock ->
            saveRigPose("clock_$idx", clock.groupRoot, 1.0f, false, manuallyMovedClocks[idx], state)
        }
    }

    fun restoreSavedOrDefaultPoses(state: CookingStateHolder) {
        resetDefaultPoses(state)
        if (state.mrSavedPoses.isEmpty()) return

        if (state.isMrWallSnapEnabled || state.mrSavedPoses["step"]?.dockedToSurface != true) {
            state.mrSavedPoses["step"]?.let { p ->
                state.mrStepScale = p.scale.coerceIn(0.70f, 1.85f)
                val docked = state.isMrWallSnapEnabled && p.dockedToSurface
                state.mrStepWallDocked = docked
                if (p.userCustomized) userManuallyDraggedPanel = true
                stepWallHaloBar?.enabled = docked && !state.isMrLayoutLocked
                val yawRad = Math.toRadians(p.yawDegrees.toDouble()).toFloat()
                stepRigRoot?.components?.get(TransformComponent::class.java)?.apply {
                    setPosition(Vector3(p.x, p.y, p.z))
                    setQuaternion(uprightYawQuat(yawRad))
                    scaleVector = Vector3(state.mrStepScale, state.mrStepScale, state.mrStepScale)
                }
            }
        }
        if (state.isMrWallSnapEnabled || state.mrSavedPoses["video"]?.dockedToSurface != true) {
            state.mrSavedPoses["video"]?.let { p ->
                state.mrVideoScale = p.scale.coerceIn(0.65f, 2.35f)
                val docked = state.isMrWallSnapEnabled && p.dockedToSurface
                state.mrVideoWallDocked = docked
                if (p.userCustomized) userManuallyDraggedPanel = true
                videoWallHaloBar?.enabled = docked && !state.isMrLayoutLocked
                val yawRad = Math.toRadians(p.yawDegrees.toDouble()).toFloat()
                videoRigRoot?.components?.get(TransformComponent::class.java)?.apply {
                    setPosition(Vector3(p.x, p.y, p.z))
                    setQuaternion(uprightYawQuat(yawRad))
                    scaleVector = Vector3(state.mrVideoScale, state.mrVideoScale, state.mrVideoScale)
                }
            }
        }
        if (state.isMrWallSnapEnabled || state.mrSavedPoses["dock"]?.dockedToSurface != true) {
            state.mrSavedPoses["dock"]?.let { p ->
                val yawRad = Math.toRadians(p.yawDegrees.toDouble()).toFloat()
                dockRigRoot?.components?.get(TransformComponent::class.java)?.apply {
                    setPosition(Vector3(p.x, p.y, p.z))
                    setQuaternion(uprightYawQuat(yawRad))
                }
            }
        }
        clockRigs.forEachIndexed { idx, clock ->
            state.mrSavedPoses["clock_$idx"]?.let { p ->
                if (p.userCustomized) manuallyMovedClocks[idx] = true
                val yawRad = Math.toRadians(p.yawDegrees.toDouble()).toFloat()
                clock.groupRoot.components[TransformComponent::class.java]?.apply {
                    setPosition(Vector3(p.x, p.y, p.z))
                    setQuaternion(uprightYawQuat(yawRad))
                }
            }
        }
        state.mrSurfaceSnapFeedback = if (state.isMrWallSnapEnabled) "已恢复摆位" else "自由悬停"
    }

    fun applyVideoScale(scaleDelta: Float, state: CookingStateHolder) {
        if (!scaleDelta.isFinite() || scaleDelta <= 0f) return
        val next = (state.mrVideoScale * scaleDelta).coerceIn(0.65f, 2.35f)
        state.mrVideoScale = next
        videoRigRoot?.components?.get(TransformComponent::class.java)?.scaleVector = Vector3(next, next, next)
    }

    fun currentViewerPoseInWorkspace(hmdData: HMDTrackingData?): Pair<Vec3, Vec3>? {
        val wsRoot = workspaceAnchorRoot ?: return null
        if (hmdData == null) return null
        val hp = hmdData.hmdPose.position
        if (hp.x == 0f && hp.y == 0f && hp.z == 0f) return null
        val p = wsRoot.convertPositionFrom(hp, null).toVec3()
        val r = wsRoot.convertRotationFrom(hmdData.hmdPose.rotation, null)
        val f = r.rotateVector(Vector3(0f, 0f, -1f)).toVec3()
        return p to f
    }

    fun applySpatialDrag(
        hitEntity: Entity?,
        pixels: Offset3D,
        state: CookingStateHolder,
        hmdData: HMDTrackingData?,
    ) {
        if (state.isMrLayoutLocked) return
        val converter = pixelDeltaToMetersConverter ?: return
        val (kind, rig) = findDraggableRig(hitEntity) ?: return
        val transform = rig.components[TransformComponent::class.java] ?: return

        val deltaMeters = converter(pixels)
        val pos = transform.position
        val rawX = pos.x + deltaMeters.x
        val rawY = pos.y + deltaMeters.y
        val rawZ = pos.z + deltaMeters.z

        val viewer = currentViewerPoseInWorkspace(hmdData)?.first ?: Vec3(0f, 1.35f, 0f)
        val planeSnapshot = detectedPlanes.values.toList()
        if ((kind == "step" || kind == "video" || kind == "dock") && state.isMrWallSnapEnabled) {
            userManuallyDraggedPanel = true
            val freeFacingYawDeg = Math.toDegrees(
                atan2((viewer.x - rawX).toDouble(), (viewer.z - rawZ).toDouble()),
            ).toFloat()
            val snapped = PlaneSnapEngine.snapPanelToVerticalWall(
                rawX = rawX,
                rawY = rawY,
                rawZ = rawZ,
                defaultYawDegrees = freeFacingYawDeg,
                planes = planeSnapshot,
                viewerX = viewer.x,
                viewerZ = viewer.z,
            )
            transform.setPosition(Vector3(snapped.x, snapped.y, snapped.z))
            transform.setQuaternion(uprightYawQuat(Math.toRadians(snapped.yawDegrees.toDouble()).toFloat()))
            val isDocked = snapped.snappedToPlaneUuid != null
            if (isDocked) {
                mountedWallUuid = snapped.snappedToPlaneUuid
                detectedPlanes[snapped.snappedToPlaneUuid!!]?.let { mountedWallArea = it.areaSqMeters }
            }
            if (kind == "step") {
                state.mrStepWallDocked = isDocked
                stepWallHaloBar?.enabled = isDocked && !state.isMrLayoutLocked
            } else if (kind == "video") {
                state.mrVideoWallDocked = isDocked
                videoWallHaloBar?.enabled = isDocked && !state.isMrLayoutLocked
            }
            state.mrSurfaceSnapFeedback = if (isDocked) "已贴合墙面" else "自由悬空摆位"
            saveRigPose(
                key = kind,
                rig = rig,
                scale = when (kind) {
                    "video" -> state.mrVideoScale
                    "step" -> state.mrStepScale
                    else -> 1.0f
                },
                docked = isDocked,
                userCustomized = true,
                state = state,
            )
            state.persistMrSavedPoses()
        } else if (kind == "step" || kind == "video" || kind == "dock") {
            // Pure free-floating 3D hover when wall-snap toggle is OFF
            userManuallyDraggedPanel = true
            val facingYawRad = atan2((viewer.x - rawX).toDouble(), (viewer.z - rawZ).toDouble()).toFloat()
            transform.setPosition(Vector3(rawX, rawY, rawZ))
            transform.setQuaternion(uprightYawQuat(facingYawRad))
            if (kind == "step") {
                state.mrStepWallDocked = false
                stepWallHaloBar?.enabled = false
            } else if (kind == "video") {
                state.mrVideoWallDocked = false
                videoWallHaloBar?.enabled = false
            }
            state.mrSurfaceSnapFeedback = "自由悬空摆位"
            saveRigPose(
                key = kind,
                rig = rig,
                scale = when (kind) {
                    "video" -> state.mrVideoScale
                    "step" -> state.mrStepScale
                    else -> 1.0f
                },
                docked = false,
                userCustomized = true,
                state = state,
            )
            state.persistMrSavedPoses()
        } else if (kind.startsWith("clock_")) {
            val facingYawRad = atan2((viewer.x - rawX).toDouble(), (viewer.z - rawZ).toDouble()).toFloat()
            transform.setPosition(Vector3(rawX, rawY, rawZ))
            transform.setQuaternion(uprightYawQuat(facingYawRad))
            val slot = kind.removePrefix("clock_").toIntOrNull()
            if (slot != null && slot in clockRigs.indices) {
                manuallyMovedClocks[slot] = true
            }
            state.mrSurfaceSnapFeedback = "自由摆位闹钟"
            saveRigPose(kind, rig, 1.0f, docked = false, userCustomized = true, state = state)
            state.persistMrSavedPoses()
        } else {
            transform.setPosition(Vector3(rawX, rawY, rawZ))
            saveRigPose(kind, rig, 1.0f, false, userCustomized = true, state = state)
        }
    }

    fun placePlumbVerticalInFrontOfViewer(
        state: CookingStateHolder,
        hmdData: HMDTrackingData?,
        keepCustomClocks: Boolean = true,
    ) {
        val viewer = currentViewerPoseInWorkspace(hmdData)
        val eye = viewer?.first ?: Vec3(0f, 1.35f, 0f)
        val rawFwd = viewer?.second ?: Vec3(0f, 0f, -1f)
        val flatFwd = Vec3(rawFwd.x, 0f, rawFwd.z).let {
            if (it.length() > 1e-4f) it.normalized() else Vec3(0f, 0f, -1f)
        }
        val toUser = flatFwd * -1f
        val right = (Vec3(0f, 1f, 0f) cross toUser).normalized()
        val yawRad = atan2(toUser.x.toDouble(), toUser.z.toDouble()).toFloat()
        val uprightQ = uprightYawQuat(yawRad)

        val dist = 1.15f
        val center = Vec3(eye.x, eye.y + 0.02f, eye.z) + flatFwd * dist

        val stepScale = state.mrStepScale.coerceIn(0.70f, 1.85f)
        stepRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            val p = center - right * 0.34f
            setPosition(Vector3(p.x, p.y, p.z))
            setQuaternion(uprightQ)
            scaleVector = Vector3(stepScale, stepScale, stepScale)
        }
        stepWallHaloBar?.enabled = false

        val videoScale = state.mrVideoScale.coerceIn(0.65f, 2.35f)
        videoRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            val p = center + right * 0.36f
            setPosition(Vector3(p.x, p.y, p.z))
            setQuaternion(uprightQ)
            scaleVector = Vector3(videoScale, videoScale, videoScale)
        }
        videoWallHaloBar?.enabled = false

        dockRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            val p = Vec3(center.x, center.y - 0.38f, center.z)
            setPosition(Vector3(p.x, p.y, p.z))
            setQuaternion(uprightQ)
        }

        clockRigs.forEachIndexed { idx, clock ->
            if (keepCustomClocks && manuallyMovedClocks[idx]) return@forEachIndexed
            clock.groupRoot.components[TransformComponent::class.java]?.apply {
                val p = Vec3(center.x, center.y - 0.16f, center.z) +
                    right * (0.36f + idx * 0.18f) + toUser * 0.10f
                setPosition(Vector3(p.x, p.y, p.z))
                setQuaternion(uprightQ)
            }
        }
        state.mrStepWallDocked = false
        state.mrVideoWallDocked = false
    }

    fun resetDefaultPoses(state: CookingStateHolder? = null) {
        mountedWallUuid = null
        mountedWallArea = 0f
        userManuallyDraggedPanel = false
        for (i in manuallyMovedClocks.indices) manuallyMovedClocks[i] = false
        val uprightQ = uprightYawQuat(0f)

        stepRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(-0.34f, 1.38f, -1.15f))
            setQuaternion(uprightQ)
            val s = state?.mrStepScale ?: 1.00f
            scaleVector = Vector3(s, s, s)
        }
        stepWallHaloBar?.enabled = false

        videoRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(0.36f, 1.38f, -1.15f))
            setQuaternion(uprightQ)
            val s = state?.mrVideoScale ?: 1.10f
            scaleVector = Vector3(s, s, s)
        }
        videoWallHaloBar?.enabled = false

        clockRigs.forEachIndexed { idx, clock ->
            clock.groupRoot.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(0.36f + idx * 0.18f, 1.20f, -1.04f))
                setQuaternion(uprightQ)
            }
        }

        dockRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(0.0f, 0.98f, -1.15f))
            setQuaternion(uprightQ)
        }
        state?.mrStepWallDocked = false
        state?.mrVideoWallDocked = false
    }

    fun ingestPlaneAnchor(anchor: PlaneAnchor, state: CookingStateHolder): Boolean {
        val wsRoot = workspaceAnchorRoot ?: return false
        val uuidStr = anchor.anchorUUID.toString()
        val anchorPos = wsRoot.convertPositionFrom(anchor.transform.position, null)
        val rotQuat = wsRoot.convertRotationFrom(anchor.transform.rotation.toQuat(), null)
        val basisX = rotQuat.rotateVector(Vector3(1f, 0f, 0f)).toVec3()
        val basisY = rotQuat.rotateVector(Vector3(0f, 1f, 0f)).toVec3()
        val basisZ = rotQuat.rotateVector(Vector3(0f, 0f, 1f)).toVec3()

        val extracted = PlaneSnapEngine.extractPlaneFromAnchorData(
            uuidString = uuidStr,
            anchorPos = anchorPos.toVec3(),
            basisX = basisX,
            basisY = basisY,
            basisZ = basisZ,
            localVertices = anchor.vertices.map { it.toVec3() },
            indices = anchor.indices,
            boundingBoxWidth = anchor.boundingBoxSize.x,
            boundingBoxHeight = anchor.boundingBoxSize.y,
            isSystemVertical = anchor.planeOrientation == PlaneOrientation.VERTICAL,
            isSystemHorizontalUp = anchor.planeOrientation == PlaneOrientation.HORIZONTAL_UPWARD,
            semanticLabel = anchor.semantics.toString(),
        )
        detectedPlanes[uuidStr] = extracted
        state.mrDetectedPlaneCount = detectedPlanes.size
        return true
    }

    private fun applyWallMountLayout(
        layout: com.pico.cookassistant.mr.KitchenWallMountLayout,
        state: CookingStateHolder,
    ) {
        mountedWallUuid = layout.wallUuid
        mountedWallArea = layout.wallArea
        mountedLateralOffset = layout.lateralOffsetOnWall
        mountedOffsetY = layout.mountOffsetYFromWallCenter

        state.mrStepScale = layout.stepPose.scale
        state.mrVideoScale = layout.videoPose.scale
        state.mrStepWallDocked = true
        state.mrVideoWallDocked = true

        stepRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(layout.stepPose.position.x, layout.stepPose.position.y, layout.stepPose.position.z))
            setQuaternion(uprightYawQuat(layout.stepPose.yawRadians))
            scaleVector = Vector3(layout.stepPose.scale, layout.stepPose.scale, layout.stepPose.scale)
        }
        stepWallHaloBar?.enabled = !state.isMrLayoutLocked

        videoRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(layout.videoPose.position.x, layout.videoPose.position.y, layout.videoPose.position.z))
            setQuaternion(uprightYawQuat(layout.videoPose.yawRadians))
            scaleVector = Vector3(layout.videoPose.scale, layout.videoPose.scale, layout.videoPose.scale)
        }
        videoWallHaloBar?.enabled = !state.isMrLayoutLocked

        dockRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(layout.dockPose.position.x, layout.dockPose.position.y, layout.dockPose.position.z))
            setQuaternion(uprightYawQuat(layout.dockPose.yawRadians))
        }

        clockRigs.forEachIndexed { idx, clock ->
            // Never overwrite clocks that the user intentionally placed beside their pots!
            if (manuallyMovedClocks[idx]) return@forEachIndexed
            val pose = layout.clockPoses.getOrNull(idx)
            if (pose != null) {
                clock.groupRoot.components[TransformComponent::class.java]?.apply {
                    setPosition(Vector3(pose.position.x, pose.position.y, pose.position.z))
                    setQuaternion(uprightYawQuat(pose.yawRadians))
                }
            }
        }

        state.mrSurfaceSnapFeedback = "已固定前方墙面"
        saveAllPoses(state)
    }

    fun mountWorkspaceToFrontWall(
        state: CookingStateHolder,
        hmdData: HMDTrackingData?,
    ): Boolean {
        val viewer = currentViewerPoseInWorkspace(hmdData) ?: return false
        val layout = PlaneSnapEngine.computeKitchenWallMountLayout(
            viewerPos = viewer.first,
            viewerForward = viewer.second,
            planes = detectedPlanes.values.toList(),
            maxClockSlots = MAX_MR_CLOCK_SLOTS,
        ) ?: return false

        applyWallMountLayout(layout, state)
        return true
    }

    fun refreshLatchedWallMount(
        state: CookingStateHolder,
        hmdData: HMDTrackingData?,
    ): Boolean {
        val wallId = mountedWallUuid ?: return false
        val wall = detectedPlanes[wallId] ?: return false
        val viewerPos = currentViewerPoseInWorkspace(hmdData)?.first ?: Vec3(0f, 1.35f, 0f)
        val layout = PlaneSnapEngine.reprojectMountedWallLayout(
            wall = wall,
            viewerPos = viewerPos,
            lateralOffsetOnWall = mountedLateralOffset,
            mountOffsetYFromWallCenter = mountedOffsetY,
            stepScale = state.mrStepScale,
            videoScale = state.mrVideoScale,
            planes = detectedPlanes.values.toList(),
            maxClockSlots = MAX_MR_CLOCK_SLOTS,
        )
        applyWallMountLayout(layout, state)
        return true
    }

    fun updatePalmHudTransform(palmHud: PalmHudTransform, hmdData: HMDTrackingData?) {
        val hudRoot = palmHudRigRoot ?: return
        hudRoot.enabled = palmHud.visible
        if (!palmHud.visible) return
        val wsRoot = workspaceAnchorRoot ?: return
        val stagePos = Vector3(palmHud.position.x, palmHud.position.y, palmHud.position.z)
        val localPos = wsRoot.convertPositionFrom(stagePos, null)
        val localViewerPos = hmdData?.hmdPose?.position?.let { hp ->
            if (hp.x != 0f || hp.y != 0f || hp.z != 0f) wsRoot.convertPositionFrom(hp, null) else null
        }
        val toViewer = if (localViewerPos != null) {
            Vec3(localViewerPos.x - localPos.x, localViewerPos.y - localPos.y, localViewerPos.z - localPos.z)
        } else {
            Vec3(0f, 0.15f, 1f)
        }
        val horiz = hypot(toViewer.x.toDouble(), toViewer.z.toDouble()).coerceAtLeast(1e-4)
        val localYawDeg = Math.toDegrees(atan2(toViewer.x.toDouble(), toViewer.z.toDouble())).toFloat()
        val localPitchDeg = (-Math.toDegrees(atan2(toViewer.y.toDouble(), horiz)))
            .toFloat()
            .coerceIn(-38f, 38f)
        hudRoot.components[TransformComponent::class.java]?.apply {
            setPosition(localPos)
            setQuaternion(EulerAngles(localPitchDeg, localYawDeg, 0f).toQuat())
            scaleVector = Vector3(0.64f, 0.64f, 0.64f)
        }
    }

    fun collectRingingClockTargets(state: CookingStateHolder): List<RingingClockTarget> {
        val wsRoot = workspaceAnchorRoot ?: return emptyList()
        val result = ArrayList<RingingClockTarget>(MAX_MR_CLOCK_SLOTS)
        for (rig in clockRigs) {
            if (!rig.groupRoot.selfEnabled) continue
            val timerId = rig.boundTimerId ?: continue
            val timer = state.activeTimers.firstOrNull { it.id == timerId } ?: continue
            if (!timer.isRinging) continue
            val localPos = rig.groupRoot.components[TransformComponent::class.java]?.position ?: continue
            val stagePos = wsRoot.convertPositionTo(localPos, null)
            result.add(RingingClockTarget(timerId = timerId, position = stagePos.toVec3()))
        }
        return result
    }

    fun destroyAll(state: CookingStateHolder) {
        clockRigs.forEach { clock ->
            clock.boundTimerId?.let { state.unbindBeaconEntityForAudio(it) }
            clock.boundTimerId = null
        }
        detectedPlanes.clear()
        runCatching { planeRefRoot?.destroy(true) }
        runCatching { workspaceAnchorRoot?.destroy(true) }
        runCatching { gestureFeedbackRigRoot?.destroy(true) }
        planeRefRoot = null
        workspaceAnchorRoot = null
        palmHudRigRoot = null
        gestureFeedbackRigRoot = null
        stepGrabBarEntity = null
        videoGrabBarEntity = null
        pixelDeltaToMetersConverter = null
    }
}

/**
 * Full-Space MR Kitchen Stage (`StageStyle.Mixed` + `UpperLimbRenderMode.Visible`):
 * - High-contrast optical scrim panels that remain crisp against bright kitchen daylight
 * - Forward-wall latching without rear-wall hijacking
 * - Fixed physical 3D clock slot bindings + dynamic collider positioning (zero button occlusion)
 */
@Composable
fun KitchenMRStage() {
    val context = LocalContext.current
    val state = CookingSession.getOrCreate(context)
    val navigator = LocalSpatialNavigator.current
    val audioEffectPlayer = LocalAudioEffectPlayer.current
    val scope = rememberCoroutineScope()
    val owner = remember { KitchenMrSceneOwner() }
    val isStageFocused by LocalSpatialContainerStateManager.current.isFocused

    val hmdProviderRef = remember { AtomicReference<HMDTrackingProvider?>(null) }
    val handProviderRef = remember { AtomicReference<HandTrackingProvider?>(null) }
    val hmdListenerRef = remember { AtomicReference<DataProvider.DataListener<HMDTrackingData>?>(null) }
    val handListenerRef = remember { AtomicReference<DataProvider.DataListener<HandTrackingData>?>(null) }
    val latestHandRef = remember { AtomicReference<HandTrackingData?>(null) }
    val latestHmdRef = remember { AtomicReference<HMDTrackingData?>(null) }
    val hmdFrameCount = remember { AtomicInteger(0) }
    val handFrameCount = remember { AtomicInteger(0) }
    val gestureEngine = remember { KitchenHandGestureEngine() }

    var spatialSceneReady by remember { mutableStateOf(false) }
    var stageEnteredFallbackReady by remember { mutableStateOf(false) }
    var gesturePrimingState by remember { mutableStateOf(GesturePrimingState()) }
    var gestureConfirmBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var gesturePermissionRequestToken by remember { mutableIntStateOf(0) }
    var hmdReady by remember { mutableStateOf(false) }
    var planeUpdateVersion by remember { mutableIntStateOf(0) }

    val stopHmdProvider: () -> Unit = {
        val oldProv = hmdProviderRef.getAndSet(null)
        val oldListener = hmdListenerRef.getAndSet(null)
        if (oldProv != null) {
            if (oldListener != null) runCatching { oldProv.removeListener(oldListener) }
            runCatching { oldProv.stop() }
        }
    }

    val startFreshHmdProvider: (String) -> Unit = { reason ->
        stopHmdProvider()
        val provider = HMDTrackingProvider()
        val listener = DataProvider.DataListener<HMDTrackingData> { data ->
            latestHmdRef.set(data)
            hmdFrameCount.incrementAndGet()
            val hp = data.hmdPose.position
            if (!hmdReady && (hp.x != 0f || hp.y != 0f || hp.z != 0f)) {
                hmdReady = true
            }
        }
        hmdProviderRef.set(provider)
        hmdListenerRef.set(listener)
        val res = runCatching {
            provider.addListener(listener)
            provider.start()
        }.getOrNull()
        Log.i("KitchenMRGesture", "HMDTrackingProvider start ($reason): result=$res state=${provider.state} support=${provider.supportState}")
    }

    val stopHandProvider: () -> Unit = {
        val oldProv = handProviderRef.getAndSet(null)
        val oldListener = handListenerRef.getAndSet(null)
        if (oldProv != null) {
            if (oldListener != null) runCatching { oldProv.removeListener(oldListener) }
            runCatching { oldProv.stop() }
        }
        latestHandRef.set(null)
    }

    val startFreshHandProvider: (String) -> Unit = { reason ->
        stopHandProvider()
        val provider = HandTrackingProvider()
        val listener = DataProvider.DataListener<HandTrackingData> { data ->
            latestHandRef.set(data)
            handFrameCount.incrementAndGet()
        }
        handProviderRef.set(provider)
        handListenerRef.set(listener)
        val res = runCatching {
            provider.addListener(listener)
            provider.start()
        }.getOrNull()
        Log.i("KitchenMRGesture", "HandTrackingProvider start ($reason): result=$res state=${provider.state} support=${provider.supportState}")
    }

    LaunchedEffect(gestureConfirmBanner) {
        if (gestureConfirmBanner != null) {
            delay(1500L)
            gestureConfirmBanner = null
        }
    }

    LaunchedEffect(spatialSceneReady) {
        if (spatialSceneReady && !stageEnteredFallbackReady) {
            delay(450L)
            stageEnteredFallbackReady = true
        }
    }

    val fullSpaceReady = spatialSceneReady && (isStageFocused || stageEnteredFallbackReady)

    DisposableEffect(fullSpaceReady) {
        if (!fullSpaceReady) {
            onDispose { }
        } else {
            startFreshHmdProvider("fullSpaceReady focused=$isStageFocused")
            onDispose {
                stopHmdProvider()
                latestHmdRef.set(null)
            }
        }
    }

    LaunchedEffect(state.isMrHandGestureEnabled, gesturePermissionRequestToken) {
        val granted = ContextCompat.checkSelfPermission(context, PERM_HAND_TRACKING) ==
            PackageManager.PERMISSION_GRANTED
        state.isMrHandPermissionGranted = granted
        if (state.isMrHandGestureEnabled && !granted) {
            context.findActivity()?.let { act ->
                runCatching {
                    ActivityCompat.requestPermissions(act, arrayOf(PERM_HAND_TRACKING), REQ_HAND_TRACKING)
                }
            }
        }
    }

    DisposableEffect(fullSpaceReady, state.isMrHandGestureEnabled) {
        if (!state.isMrHandGestureEnabled) {
            stopHandProvider()
            gestureEngine.reset()
            owner.palmHudRigRoot?.enabled = false
            gesturePrimingState = GesturePrimingState()
            onDispose { }
        } else if (!fullSpaceReady) {
            onDispose { }
        } else {
            startFreshHandProvider("fullSpaceReady focused=$isStageFocused")
            onDispose {
                stopHandProvider()
                gestureEngine.reset()
                owner.palmHudRigRoot?.enabled = false
                gesturePrimingState = GesturePrimingState()
            }
        }
    }

    LaunchedEffect(owner, fullSpaceReady, isStageFocused, state.isMrHandGestureEnabled) {
        if (!fullSpaceReady) return@LaunchedEffect
        var loopCounter = 0
        var lastHmdRestartAt = SystemClock.elapsedRealtime()
        var lastHandRestartAt = SystemClock.elapsedRealtime()

        // When focus settles on Stage, ensure any stalled pre-focus provider gets a clean restart
        if (isStageFocused) {
            if (hmdFrameCount.get() == 0) {
                lastHmdRestartAt = SystemClock.elapsedRealtime()
                startFreshHmdProvider("stageFocused")
            }
            if (state.isMrHandGestureEnabled && handFrameCount.get() == 0) {
                lastHandRestartAt = SystemClock.elapsedRealtime()
                startFreshHandProvider("stageFocused")
            }
        }

        while (isActive) {
            val nowMs = SystemClock.elapsedRealtime()
            loopCounter++

            if (loopCounter % 30 == 0) {
                val hmdProv = hmdProviderRef.get()
                val hmdBadState = hmdProv == null ||
                    hmdProv.state == DataProvider.State.STOPPED ||
                    hmdProv.state == DataProvider.State.CREATED
                val hmdStalled = !hmdReady && (nowMs - lastHmdRestartAt) >= 900L
                if (hmdBadState || hmdStalled) {
                    lastHmdRestartAt = nowMs
                    startFreshHmdProvider("watchdog bad=$hmdBadState frames=${hmdFrameCount.get()}")
                }

                if (state.isMrHandGestureEnabled) {
                    val granted = ContextCompat.checkSelfPermission(context, PERM_HAND_TRACKING) ==
                        PackageManager.PERMISSION_GRANTED
                    state.isMrHandPermissionGranted = granted
                    val handProv = handProviderRef.get()
                    val handBadState = handProv == null ||
                        handProv.state == DataProvider.State.STOPPED ||
                        handProv.state == DataProvider.State.CREATED
                    val handStalled = granted && handFrameCount.get() == 0 && (nowMs - lastHandRestartAt) >= 1100L
                    if (handBadState || handStalled) {
                        lastHandRestartAt = nowMs
                        startFreshHandProvider("watchdog bad=$handBadState frames=${handFrameCount.get()}")
                    }
                }
            }

            if (state.isMrHandGestureEnabled) {
                val handProv = handProviderRef.get()
                val hmdProv = hmdProviderRef.get()
                val handData = latestHandRef.get() ?: runCatching { handProv?.latestData }.getOrNull()
                val hmdData = latestHmdRef.get() ?: runCatching { hmdProv?.latestData }.getOrNull()
                if (hmdData != null) {
                    val hmdRot = hmdData.hmdPose.rotation
                    val headSnapshot = HeadPoseSnapshot(
                        position = hmdData.hmdPose.position.toVec3(),
                        forward = hmdRot.rotateVector(Vector3(0f, 0f, -1f)).toVec3(),
                        up = hmdRot.rotateVector(Vector3(0f, 1f, 0f)).toVec3(),
                        right = hmdRot.rotateVector(Vector3(1f, 0f, 0f)).toVec3(),
                    )
                    val leftSnap = toSkeletonSnapshot(
                        pose = handData?.left,
                        pinchValue = handData?.leftPinch?.takeIf { it.isReady }?.pinchValue ?: 0f,
                        isLeft = true,
                    )
                    val rightSnap = toSkeletonSnapshot(
                        pose = handData?.right,
                        pinchValue = handData?.rightPinch?.takeIf { it.isReady }?.pinchValue ?: 0f,
                        isLeft = false,
                    )
                    val ringingTargets = owner.collectRingingClockTargets(state)
                    val frame = gestureEngine.update(
                        timestampMs = nowMs,
                        head = headSnapshot,
                        leftHand = leftSnap,
                        rightHand = rightSnap,
                        ringingClocks = ringingTargets,
                    )

                    owner.updatePalmHudTransform(frame.palmHud, hmdData)
                    if (loopCounter % 40 == 0 && (leftSnap != null || rightSnap != null)) {
                        val lThumb = leftSnap?.let { gestureEngine.isThumbsUpPose(it, headSnapshot.up) } ?: false
                        val rThumb = rightSnap?.let { gestureEngine.isThumbsUpPose(it, headSnapshot.up) } ?: false
                        val lWrist = leftSnap?.let { gestureEngine.isLookingAtWrist(headSnapshot, it, frame.palmHud.visible && frame.palmHud.isLeftWrist) } ?: false
                        val rWrist = rightSnap?.let { gestureEngine.isLookingAtWrist(headSnapshot, it, frame.palmHud.visible && !frame.palmHud.isLeftWrist) } ?: false
                        Log.i(
                            "KitchenMRGesture",
                            "diag head=(${"%.2f".format(headSnapshot.position.x)},${"%.2f".format(headSnapshot.position.y)},${"%.2f".format(headSnapshot.position.z)}) " +
                                "L=(present=${leftSnap != null},thumbUp=$lThumb,wrist=$lWrist,pinch=${"%.2f".format(leftSnap?.pinchValue ?: 0f)}) " +
                                "R=(present=${rightSnap != null},thumbUp=$rThumb,wrist=$rWrist,pinch=${"%.2f".format(rightSnap?.pinchValue ?: 0f)}) " +
                                "hud=(vis=${frame.palmHud.visible},left=${frame.palmHud.isLeftWrist}) prime=${frame.priming.kind}",
                        )
                    }

                    val prevPriming = gesturePrimingState
                    if (
                        frame.priming.kind != prevPriming.kind ||
                        abs(frame.priming.progress - prevPriming.progress) >= 0.05f
                    ) {
                        gesturePrimingState = frame.priming
                    }

                    when (val action = frame.action) {
                        is HandGestureAction.NextStep -> {
                            val recipe = state.activeGuideRecipe
                            if (recipe != null && state.activeGuideStepIndex < recipe.steps.lastIndex) {
                                state.moveGuideStep(+1)
                                runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateSuccess) }
                                gestureConfirmBanner = "${action.sourceLabel} · 第 ${state.activeGuideStepIndex + 1} 步" to true
                            } else {
                                runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                                gestureConfirmBanner = "已是最后一步" to false
                            }
                        }
                        is HandGestureAction.PrevStep -> {
                            val recipe = state.activeGuideRecipe
                            if (recipe != null && state.activeGuideStepIndex > 0) {
                                state.moveGuideStep(-1)
                                runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                                gestureConfirmBanner = "${action.sourceLabel} · 第 ${state.activeGuideStepIndex + 1} 步" to true
                            } else {
                                runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                                gestureConfirmBanner = "已是第一步" to false
                            }
                        }
                        is HandGestureAction.SilenceAlarm -> {
                            if (state.silenceAnyRingingAlarm(action.timerId)) {
                                runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateSuccess) }
                                gestureConfirmBanner = "${action.sourceLabel} · 闹钟已停" to true
                            }
                        }
                        null -> Unit
                    }
                }
            }
            delay(25L)
        }
    }

    LaunchedEffect(Unit) {
        state.isInMrStage = true
        if (state.mrSavedPoses.values.none { it.dockedToSurface || it.userCustomized }) {
            state.mrSavedPoses.clear()
        }
    }

    LaunchedEffect(isStageFocused) {
        for (attempt in 0 until 25) {
            if (!state.isInMrStage) break
            val minimized = runCatching { navigator.minimizeWindowContainer(MAIN_WINDOW_CONTAINER_ID) }
                .getOrDefault(false)
            if (minimized) break
            delay(80L)
        }
    }

    LaunchedEffect(hmdReady) {
        val staleDockedWhenOff = !state.isMrWallSnapEnabled && state.mrSavedPoses["step"]?.dockedToSurface == true
        if (hmdReady &&
            owner.mountedWallUuid == null &&
            !owner.userManuallyDraggedPanel &&
            (state.mrSavedPoses.isEmpty() || staleDockedWhenOff)
        ) {
            owner.placePlumbVerticalInFrontOfViewer(state, latestHmdRef.get())
        }
    }

    LaunchedEffect(owner, state.isMrWallSnapEnabled, state.isMrLayoutLocked) {
        val allowWallSnap = state.isMrWallSnapEnabled && !state.isMrLayoutLocked
        owner.stepWallHaloBar?.enabled = state.mrStepWallDocked && allowWallSnap
        owner.videoWallHaloBar?.enabled = state.mrVideoWallDocked && allowWallSnap
        if (!allowWallSnap) {
            runCatching { PlaneTrackingManager.stop() }
            return@LaunchedEffect
        }
        delay(160L)
        val collectorJob = launch {
            runCatching {
                PlaneTrackingManager.anchorUpdates().collect { update ->
                    val anchor = update.anchor
                    when (update.event) {
                        AnchorUpdate.Event.ADDED,
                        AnchorUpdate.Event.UPDATED,
                        AnchorUpdate.Event.LOADED -> {
                            if (owner.ingestPlaneAnchor(anchor, state)) {
                                planeUpdateVersion++
                            }
                        }
                        AnchorUpdate.Event.REMOVED -> {
                            val removedId = anchor.anchorUUID.toString()
                            owner.detectedPlanes.remove(removedId)
                            if (owner.mountedWallUuid == removedId) {
                                owner.mountedWallUuid = null
                                owner.mountedWallArea = 0f
                            }
                            state.mrDetectedPlaneCount = owner.detectedPlanes.size
                        }
                        else -> Unit
                    }
                }
            }
        }
        runCatching { PlaneTrackingManager.start() }
        repeat(8) {
            if (PlaneTrackingManager.state == TrackingState.RUNNING) return@repeat
            delay(150L)
        }
        if (PlaneTrackingManager.state == TrackingState.RUNNING) {
            val loaded = runCatching { PlaneTrackingManager.loadAllAnchors() }.getOrNull()
            if (!loaded.isNullOrEmpty()) {
                loaded.forEach { owner.ingestPlaneAnchor(it, state) }
                planeUpdateVersion++
            }
        }
        collectorJob.join()
    }

    // Auto-mount ONLY when Wall-Snap toggle is ON
    LaunchedEffect(planeUpdateVersion, hmdReady, state.isMrWallSnapEnabled) {
        if (!state.isMrWallSnapEnabled || !hmdReady || state.isMrLayoutLocked || owner.userManuallyDraggedPanel) {
            return@LaunchedEffect
        }
        if (owner.detectedPlanes.isEmpty()) return@LaunchedEffect
        val hmd = latestHmdRef.get()
        if (owner.mountedWallUuid == null) {
            if (owner.mountWorkspaceToFrontWall(state = state, hmdData = hmd)) {
                runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateSuccess) }
                gestureConfirmBanner = "已开启自动挂墙 · 已贴合前方墙面" to true
            }
        } else {
            owner.refreshLatchedWallMount(state, hmd)
        }
    }

    val handleToggleWallSnap: () -> Unit = {
        val enableWallSnap = !state.isMrWallSnapEnabled
        state.isMrWallSnapEnabled = enableWallSnap
        if (enableWallSnap) {
            state.isMrLayoutLocked = false
            owner.userManuallyDraggedPanel = false
            owner.mountedWallUuid = null
            owner.mountedWallArea = 0f
            if (owner.mountWorkspaceToFrontWall(state, latestHmdRef.get())) {
                state.persistMrSavedPoses()
                runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateSuccess) }
                gestureConfirmBanner = "已开启自动挂墙 · 已贴合前方墙面" to true
            } else {
                runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateOn) }
                gestureConfirmBanner = "已开启自动挂墙 · 正在识别墙面…" to true
            }
        } else {
            owner.mountedWallUuid = null
            owner.mountedWallArea = 0f
            owner.userManuallyDraggedPanel = true
            state.mrStepWallDocked = false
            state.mrVideoWallDocked = false
            owner.stepWallHaloBar?.enabled = false
            owner.videoWallHaloBar?.enabled = false
            owner.placePlumbVerticalInFrontOfViewer(state, latestHmdRef.get(), keepCustomClocks = true)
            owner.saveAllPoses(state)
            state.persistMrSavedPoses()
            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateOff) }
            gestureConfirmBanner = "已关闭挂墙 · 自由移动悬停" to true
        }
    }

    LaunchedEffect(state.mrSummonPanelsToken) {
        if (state.mrSummonPanelsToken > 0) {
            state.isMrWallSnapEnabled = false
            owner.mountedWallUuid = null
            owner.mountedWallArea = 0f
            owner.userManuallyDraggedPanel = true
            state.mrStepWallDocked = false
            state.mrVideoWallDocked = false
            owner.stepWallHaloBar?.enabled = false
            owner.videoWallHaloBar?.enabled = false
            owner.placePlumbVerticalInFrontOfViewer(state, latestHmdRef.get(), keepCustomClocks = true)
            owner.saveAllPoses(state)
            state.persistMrSavedPoses()
            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
            gestureConfirmBanner = "已将烹饪面板召回眼前" to true
        }
    }

    LaunchedEffect(state.mrResetLayoutToken) {
        if (state.mrResetLayoutToken > 0) {
            state.mrSavedPoses.clear()
            state.mrVideoScale = 1.10f
            state.mrStepScale = 1.00f
            owner.mountedWallUuid = null
            owner.mountedWallArea = 0f
            owner.userManuallyDraggedPanel = false
            owner.placePlumbVerticalInFrontOfViewer(state, latestHmdRef.get(), keepCustomClocks = false)
            state.persistMrSavedPoses()
            state.mrSurfaceSnapFeedback = "已重置摆位"
        }
    }

    LaunchedEffect(state.mrVideoScale) {
        val s = state.mrVideoScale.coerceIn(0.65f, 2.35f)
        owner.videoRigRoot?.components?.get(TransformComponent::class.java)?.scaleVector = Vector3(s, s, s)
    }

    LaunchedEffect(state.mrStepScale) {
        val s = state.mrStepScale.coerceIn(0.70f, 1.85f)
        owner.stepRigRoot?.components?.get(TransformComponent::class.java)?.scaleVector = Vector3(s, s, s)
    }

    // Fixed physical 3D clock slot bindings: slot index NEVER shifts when another slot's timer is removed
    val slotTimers: List<KitchenTimerItem?> = remember(
        state.mrClockSlotTimerIds.toList(),
        state.activeTimers.toList(),
    ) {
        List(MAX_MR_CLOCK_SLOTS) { slot ->
            val boundId = state.mrClockSlotTimerIds.getOrNull(slot)
            boundId?.let { id -> state.activeTimers.firstOrNull { it.id == id } }
        }
    }
    val firstIdleClockSlot = remember(slotTimers) {
        slotTimers.indexOfFirst { it == null }
    }

    LaunchedEffect(slotTimers, firstIdleClockSlot) {
        slotTimers.forEachIndexed { slot, timer ->
            val rig = owner.clockRigs[slot]
            val showSlot = timer != null || slot == firstIdleClockSlot
            rig.groupRoot.enabled = showSlot

            val prevId = rig.boundTimerId
            if (prevId != null && prevId != timer?.id) {
                state.unbindBeaconEntityForAudio(prevId)
                rig.boundTimerId = null
            }
            if (timer != null && rig.boundTimerId != timer.id) {
                state.bindBeaconEntityForAudio(timer.id, rig.groupRoot)
                rig.boundTimerId = timer.id
            }
        }
    }

    LaunchedEffect(state.isMrFloatingVideoVisible) {
        owner.videoRigRoot?.enabled = state.isMrFloatingVideoVisible
    }

    DisposableEffect(owner) {
        onDispose {
            if (state.mrStepWallDocked || state.mrVideoWallDocked ||
                owner.userManuallyDraggedPanel || owner.manuallyMovedClocks.any { it }
            ) {
                owner.saveAllPoses(state)
                state.persistMrSavedPoses()
            }
            spatialSceneReady = false
            stopHandProvider()
            stopHmdProvider()
            runCatching { navigator.restoreWindowContainer(MAIN_WINDOW_CONTAINER_ID) }
            state.isInMrStage = false
            runCatching { PlaneTrackingManager.stop() }
            owner.destroyAll(state)
        }
    }

    val holoStepPanelSize = panelSize(468.dp, Dp.Unspecified)
    val floatingVideoPanelSize = panelSize(480.dp, Dp.Unspecified)
    val clockDialCardSize = panelSize(Dp.Unspecified, Dp.Unspecified)
    val controlDockPanelSize = panelSize(472.dp, Dp.Unspecified)
    val palmHudPanelSize = panelSize(324.dp, Dp.Unspecified)
    val gestureFeedbackPanelSize = panelSize(320.dp, Dp.Unspecified)

    val stepGlassStyle = AttachmentPanelStyle(
        backgroundMaterial = Material.Regular,
        cornerRadius = KitchenRadii.Panel,
        highlight = MaterialHighlight.Visible,
    )
    val videoGlassStyle = AttachmentPanelStyle(
        backgroundMaterial = Material.Regular,
        cornerRadius = 24.dp,
        highlight = MaterialHighlight.Visible,
    )
    val objCardGlassStyle = AttachmentPanelStyle(
        backgroundMaterial = Material.Regular,
        cornerRadius = 24.dp,
        highlight = MaterialHighlight.Visible,
    )
    val clockAutoGlassStyle = AttachmentPanelStyle(
        backgroundMaterial = Material.None,
    )
    val dockGlassStyle = AttachmentPanelStyle(
        backgroundMaterial = Material.Regular,
        cornerRadius = KitchenRadii.Pill,
        highlight = MaterialHighlight.Visible,
    )

    val onExitMrAction: () -> Unit = {
        runCatching { navigator.restoreWindowContainer(MAIN_WINDOW_CONTAINER_ID) }
        state.isInMrStage = false
        scope.launch(Dispatchers.Default) { navigator.closeStage() }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        SpatialView(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .pointerInput(context, owner) {
                    detectSpatialDragGesture(
                        context = context,
                        targetedToEntity = TargetEntity.any { owner.findDraggableRig(it) != null },
                    ) { event ->
                        owner.applySpatialDrag(event.targetEntity, event.dragAmount, state, latestHmdRef.get())
                    }
                }
                .pointerInput(context, owner) {
                    detectSpatialScaleGesture(
                        context = context,
                        targetedToEntity = TargetEntity.any { owner.isVideoRigEntity(it) },
                    ) { event ->
                        owner.applyVideoScale(event.scaleValue, state)
                    }
                },
            attachments = {
                AttachmentPanel(
                    id = PANEL_ID_HOLO_STEP,
                    size = holoStepPanelSize,
                    alignment = AttachmentPanelComponent.Alignment.CENTER,
                    style = stepGlassStyle,
                ) {
                    MrHoloStepPanelContent(
                        state = state,
                        onHeightMeasuredPx = { h -> owner.updatePanelGrabOffset("step", h) },
                        onExitMr = onExitMrAction,
                        onCornerResizeDrag = { dScale ->
                            owner.applyCornerScaleDelta("step", dScale, state)
                        },
                    )
                }

                AttachmentPanel(
                    id = PANEL_ID_FLOATING_VIDEO,
                    size = floatingVideoPanelSize,
                    alignment = AttachmentPanelComponent.Alignment.CENTER,
                    style = videoGlassStyle,
                ) {
                    MrFloatingVideoPanelContent(
                        state = state,
                        onHeightMeasuredPx = { h -> owner.updatePanelGrabOffset("video", h) },
                        onCornerResizeDrag = { dScale ->
                            owner.applyCornerScaleDelta("video", dScale, state)
                        },
                    )
                }

                for (slot in 0 until MAX_MR_CLOCK_SLOTS) {
                    AttachmentPanel(
                        id = "mr-clock-card-$slot",
                        size = clockDialCardSize,
                        alignment = AttachmentPanelComponent.Alignment.CENTER,
                        style = clockAutoGlassStyle,
                    ) {
                        val timer = slotTimers.getOrNull(slot)
                        MrClockDialCard(
                            slotIndex = slot,
                            timer = timer,
                            isExpanded = slot in state.mrExpandedClockSlots,
                            onHeightMeasuredPx = { h -> owner.updateClockGrabOffset(slot, h) },
                            onToggleExpand = { state.toggleMrClockExpanded(slot) },
                            state = state,
                        )
                    }
                }

                AttachmentPanel(
                    id = PANEL_ID_CONTROL_DOCK,
                    size = controlDockPanelSize,
                    alignment = AttachmentPanelComponent.Alignment.CENTER,
                    style = dockGlassStyle,
                ) {
                    MrControlDockContent(
                        state = state,
                        onRequestGesturePermission = { gesturePermissionRequestToken++ },
                        onToggleWallSnap = handleToggleWallSnap,
                        onExitMr = onExitMrAction,
                    )
                }

                AttachmentPanel(
                    id = PANEL_ID_PALM_HUD,
                    size = palmHudPanelSize,
                    alignment = AttachmentPanelComponent.Alignment.CENTER,
                    style = objCardGlassStyle,
                ) {
                    MrWristTimerHudContent(
                        state = state,
                        onUserInteract = {
                            gestureEngine.notifyWristHudInteraction(SystemClock.elapsedRealtime())
                        },
                        onActionToast = { msg -> gestureConfirmBanner = msg to true },
                    )
                }

                AttachmentPanel(
                    id = PANEL_ID_GESTURE_FEEDBACK,
                    size = gestureFeedbackPanelSize,
                    alignment = AttachmentPanelComponent.Alignment.CENTER,
                    style = clockAutoGlassStyle,
                ) {
                    MrGestureFeedbackCapsule(
                        priming = gesturePrimingState,
                        confirmBanner = gestureConfirmBanner,
                        state = state,
                    )
                }
            },
            initial = { content, attachments ->
                owner.pixelDeltaToMetersConverter = { pixels ->
                    val origin = content.convertPosition(
                        Vector3(0f, 0f, 0f),
                        ViewCoordinateSpace.Local,
                        content.localSpatialCoordinateSpace,
                    )
                    val end = content.convertPosition(
                        Vector3(pixels.x, pixels.y, pixels.z),
                        ViewCoordinateSpace.Local,
                        content.localSpatialCoordinateSpace,
                    )
                    Vector3(end.x - origin.x, end.y - origin.y, end.z - origin.z)
                }

                val refRoot = Entity().apply { setName("KitchenPlaneReference") }
                owner.planeRefRoot = refRoot
                content.addEntity(refRoot)

                val workspaceRoot = Entity().apply {
                    setName("KitchenStageWorldRoot")
                }
                owner.workspaceAnchorRoot = workspaceRoot
                content.addEntity(workspaceRoot)

                // 1. Focal Step + Ingredients + Safety Panel
                val stepRig = Entity().apply { setName("HoloStepRig") }
                owner.stepRigRoot = stepRig
                attachments.entity(PANEL_ID_HOLO_STEP)?.let { panel -> stepRig.addChild(panel) }
                val stepGrab = createOpticalCrystalGrabBar(
                    barWidthMeters = 0.24f,
                    localOffset = Vector3(0f, -0.32f, 0.008f),
                )
                owner.stepGrabBarEntity = stepGrab
                stepRig.addChild(stepGrab)
                val stepWallHalo = createWallDockLightRail(widthMeters = 0.30f, localOffset = Vector3(0f, 0.30f, -0.010f))
                owner.stepWallHaloBar = stepWallHalo
                stepRig.addChild(stepWallHalo)
                workspaceRoot.addChild(stepRig)

                // 2. Resizable Floating Tutorial Video Panel
                val videoRig = Entity().apply { setName("FloatingVideoRig") }
                owner.videoRigRoot = videoRig
                attachments.entity(PANEL_ID_FLOATING_VIDEO)?.let { panel -> videoRig.addChild(panel) }
                val videoGrab = createOpticalCrystalGrabBar(
                    barWidthMeters = 0.26f,
                    localOffset = Vector3(0f, -0.25f, 0.008f),
                )
                owner.videoGrabBarEntity = videoGrab
                videoRig.addChild(videoGrab)
                val videoWallHalo = createWallDockLightRail(widthMeters = 0.34f, localOffset = Vector3(0f, 0.23f, -0.010f))
                owner.videoWallHaloBar = videoWallHalo
                videoRig.addChild(videoWallHalo)
                workspaceRoot.addChild(videoRig)

                // 3. Expandable 2D Spatial Clock Icons with compact bottom grab handle
                owner.clockRigs.forEachIndexed { slot, clockRig ->
                    attachments.entity("mr-clock-card-$slot")?.let { cardEntity ->
                        cardEntity.components[TransformComponent::class.java]
                            ?.setPosition(Vector3(0f, 0f, 0f))
                        clockRig.groupRoot.addChild(cardEntity)
                    }
                    val clockGrab = createOpticalCrystalGrabBar(
                        barWidthMeters = 0.085f,
                        localOffset = Vector3(0f, -0.075f, 0.008f),
                    )
                    clockRig.grabBarEntity = clockGrab
                    clockRig.groupRoot.addChild(clockGrab)
                    clockRig.groupRoot.enabled = (slot == 0)
                    workspaceRoot.addChild(clockRig.groupRoot)
                }

                // 4. MR Control Dock
                val dockRig = Entity().apply { setName("ControlDockRig") }
                owner.dockRigRoot = dockRig
                attachments.entity(PANEL_ID_CONTROL_DOCK)?.let { panel -> dockRig.addChild(panel) }
                dockRig.addChild(
                    createOpticalCrystalGrabBar(
                        barWidthMeters = 0.22f,
                        localOffset = Vector3(0f, -0.074f, 0.008f),
                    ),
                )
                workspaceRoot.addChild(dockRig)

                // 5. Wrist-Glance Timer HUD (attached to workspaceRoot so local facing matches stage panels)
                val palmHudRig = Entity().apply {
                    setName("PalmMiniHudRig")
                    components[TransformComponent::class.java]?.scaleVector = Vector3(0.64f, 0.64f, 0.64f)
                }
                owner.palmHudRigRoot = palmHudRig
                attachments.entity(PANEL_ID_PALM_HUD)?.let { panel -> palmHudRig.addChild(panel) }
                palmHudRig.enabled = false
                workspaceRoot.addChild(palmHudRig)

                // 6. Camera-Attached Status, Toast, Voice & Off-Screen Alarm Capsule
                val feedbackRig = Entity().apply {
                    setName("GestureFeedbackRig")
                    val camAnchor = AnchorComponent(AnchorTarget.createCameraTarget()).apply {
                        positionOffset = Vector3(0f, -0.23f, -0.82f)
                    }
                    components[AnchorComponent::class.java] = camAnchor
                }
                owner.gestureFeedbackRigRoot = feedbackRig
                attachments.entity(PANEL_ID_GESTURE_FEEDBACK)?.let { panel -> feedbackRig.addChild(panel) }
                content.addEntity(feedbackRig)

                owner.restoreSavedOrDefaultPoses(state)
                if (owner.stepMeasuredHeightPx > 0) owner.updatePanelGrabOffset("step", owner.stepMeasuredHeightPx)
                if (owner.videoMeasuredHeightPx > 0) owner.updatePanelGrabOffset("video", owner.videoMeasuredHeightPx)
                spatialSceneReady = true
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MrHoloStepPanelContent(
    state: CookingStateHolder,
    onHeightMeasuredPx: (Int) -> Unit,
    onExitMr: () -> Unit,
    onCornerResizeDrag: (Float) -> Unit,
) {
    val recipe = state.activeGuideRecipe
    val step = state.activeGuideStep
    val shape = RoundedCornerShape(KitchenRadii.Panel)

    if (recipe == null || step == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { onHeightMeasuredPx(it.height) }
                .mrReadablePanelSurface(cornerRadius = KitchenRadii.Panel)
                .padding(22.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = KitchenIcons.ChefPot,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = KitchenColors.adaptiveChampagne(),
            )
            Text(
                text = "请先在主页选择菜品",
                style = PicoTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PicoTheme.colorScheme.labelPrimary,
            )
        }
        return
    }

    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val animatedAccent by animateColorAsState(
        targetValue = dishPalette.accent,
        animationSpec = tween(550),
        label = "MrDishAccent",
    )
    val dishTextColor = dishPalette.adaptiveTextColor()

    // In-Place Pause State
    if (state.isCookingSessionPaused) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { onHeightMeasuredPx(it.height) }
                .mrReadablePanelSurface(cornerRadius = KitchenRadii.Panel, accentRim = KitchenColors.adaptiveAmber())
                .padding(20.dp),
        ) {
            CookingPausedOverlayCard(
                state = state,
                inMrStage = true,
                onExitAction = {
                    state.resumeCookingSession()
                    onExitMr()
                },
            )
        }
        return
    }

    // In-Place Completion Summary State
    val completedRecord = state.completedSummaryRecord
    if (completedRecord != null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { onHeightMeasuredPx(it.height) }
                .mrReadablePanelSurface(cornerRadius = KitchenRadii.Panel, accentRim = KitchenColors.adaptiveSage())
                .padding(20.dp),
        ) {
            CookingCompletionOverlayCard(
                record = completedRecord,
                state = state,
                inMrStage = true,
            )
        }
        return
    }

    val stepIndex = state.activeGuideStepIndex
    val isLastStep = stepIndex >= recipe.steps.lastIndex
    val stepIngredients = remember(recipe.id, stepIndex) {
        StepIngredientMatcher.matchForStep(recipe, step)
    }
    val existingStepTimer = state.findTimerForStep(recipe.id, step.index)
    var mrTimerSec by remember(recipe.id, stepIndex) { mutableIntStateOf(step.durationSeconds.coerceIn(10, 1800)) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightMeasuredPx(it.height) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .mrReadablePanelSurface(cornerRadius = KitchenRadii.Panel, accentRim = animatedAccent)
                .padding(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Optional First-Time 4-Gesture Micro-Guide
            if (state.isMrGestureGuideVisible) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mrReadablePill(cornerRadius = KitchenRadii.Inner, accentRim = KitchenColors.adaptiveIce())
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "免手势厨房捷径（湿手可用）",
                            style = PicoTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = KitchenColors.adaptiveIce(),
                        )
                        Button(
                            onClick = { state.dismissMrGestureGuide() },
                            size = ButtonDefaults.Small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.PearlPrimary,
                                contentColor = KitchenColors.InkDark,
                            ),
                        ) {
                            Text("知道了", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Text(
                        text = "抬手看手腕 调计时器 · 右手大拇指 下步 · 左手大拇指 上步",
                        style = PicoTheme.typography.bodyTiny,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                }
            }

            // Header: Dish + Step + Segmented Tab (步骤 | 食材清单)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(animatedAccent, CircleShape),
                    )
                    Text(
                        text = "${recipe.title} · ${stepIndex + 1}/${recipe.steps.size}",
                        style = PicoTheme.typography.labelLarge,
                        color = PicoTheme.colorScheme.labelPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = step.heatLevel,
                        style = PicoTheme.typography.labelSmall,
                        color = KitchenColors.adaptiveAmber(),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .background(KitchenColors.ChampagneSoft, RoundedCornerShape(KitchenRadii.Pill))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }

                val segSize = SegmentControlDefaults.Small
                SegmentControl(
                    modifier = Modifier
                        .width(154.dp)
                        .height(segSize.height),
                    cornerRadius = segSize.containerCornerRadius(),
                ) {
                    listOf("当前步骤", "食材(${recipe.ingredients.size})").forEachIndexed { idx, label ->
                        SegmentItem(
                            selected = state.mrStepSubTabIndex == idx,
                            onClick = { state.mrStepSubTabIndex = idx },
                            title = { Text(label) },
                            contentPadding = segSize.itemContentPadding(),
                            textStyle = segSize.textStyle(),
                        )
                    }
                }
            }

            if (state.mrStepSubTabIndex == 1) {
                // Full Categorized Ingredient & Dosage Checklist inside MR!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 350.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IngredientChecklistContent(
                        state = state,
                        inMrDarkSurface = false,
                        singleRecipeOverride = recipe,
                    )
                }
            } else {
                Text(
                    text = step.title,
                    style = PicoTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PicoTheme.colorScheme.labelPrimary,
                )

                // Contextual Step Ingredient & Dosage Pills
                if (stepIngredients.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        stepIngredients.forEach { ing ->
                            Row(
                                modifier = Modifier
                                    .mrReadablePill(cornerRadius = 10.dp)
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = ing.name,
                                    style = PicoTheme.typography.labelSmall,
                                    color = PicoTheme.colorScheme.labelPrimary,
                                )
                                Text(
                                    text = ing.amount,
                                    style = PicoTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = dishTextColor,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = step.instruction,
                    style = PicoTheme.typography.bodyLargeMultiline,
                    color = PicoTheme.colorScheme.labelPrimary,
                )

                if (step.safetyTip.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(KitchenColors.ChampagneSoft, RoundedCornerShape(KitchenRadii.Inner))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = KitchenIcons.ShieldAlert,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = KitchenColors.adaptiveAmber(),
                        )
                        Text(
                            text = step.safetyTip,
                            style = PicoTheme.typography.bodySmall,
                            color = PicoTheme.colorScheme.labelPrimary,
                        )
                    }
                }

                // Single-Row Quick Step Timer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mrReadablePill(cornerRadius = KitchenRadii.Inner)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (existingStepTimer != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = KitchenIcons.TimerClock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (existingStepTimer.isRinging) KitchenColors.adaptiveRose() else KitchenColors.adaptiveSage(),
                            )
                            Text(
                                text = TimeFormat.formatClock(existingStepTimer.remainingSeconds),
                                style = PicoTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (existingStepTimer.isRinging) KitchenColors.adaptiveRose() else KitchenColors.adaptiveSage(),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (existingStepTimer.isRinging) {
                                Button(
                                    onClick = { state.acknowledgeTimerAlarm(existingStepTimer.id) },
                                    size = ButtonDefaults.Small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KitchenColors.PearlPrimary,
                                        contentColor = KitchenColors.InkDark,
                                    ),
                                ) { Text("停响", fontWeight = FontWeight.SemiBold) }
                            } else {
                                Button(
                                    onClick = { state.togglePauseTimer(existingStepTimer.id) },
                                    size = ButtonDefaults.Small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KitchenColors.GlassControlFill,
                                        contentColor = PicoTheme.colorScheme.labelPrimary,
                                    ),
                                ) { Text(if (existingStepTimer.status == TimerRiskStatus.PAUSED) "继续" else "暂停") }
                            }
                            Button(
                                onClick = { state.adjustTimerSeconds(existingStepTimer.id, +60) },
                                size = ButtonDefaults.Small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KitchenColors.GlassControlFill,
                                    contentColor = PicoTheme.colorScheme.labelPrimary,
                                ),
                            ) { Text("+1分") }
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = KitchenIcons.TimerClock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = dishTextColor,
                            )
                            Text(
                                text = TimeFormat.formatClock(mrTimerSec),
                                style = PicoTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = dishTextColor,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { mrTimerSec = (mrTimerSec - 30).coerceAtLeast(10) },
                                size = ButtonDefaults.Small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KitchenColors.GlassControlSubtle,
                                    contentColor = PicoTheme.colorScheme.labelPrimary,
                                ),
                            ) { Text("-30s") }
                            Button(
                                onClick = { mrTimerSec = (mrTimerSec + 30).coerceAtMost(3600) },
                                size = ButtonDefaults.Small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KitchenColors.GlassControlSubtle,
                                    contentColor = PicoTheme.colorScheme.labelPrimary,
                                ),
                            ) { Text("+30s") }
                            Button(
                                onClick = { state.startCurrentStepTimer(durationOverrideSeconds = mrTimerSec) },
                                size = ButtonDefaults.Small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KitchenColors.PearlPrimary,
                                    contentColor = KitchenColors.InkDark,
                                ),
                                leadingIcon = {
                                    Icon(
                                        painter = KitchenIcons.PlayTriangle,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                    )
                                },
                            ) {
                                Text("开计", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Wet-hand friendly Step Navigation + Pause + Completion Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        modifier = Modifier
                            .weight(0.9f)
                            .height(50.dp),
                        onClick = { state.moveGuideStep(-1) },
                        enabled = stepIndex > 0,
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                        leadingIcon = {
                            Icon(
                                painter = KitchenIcons.ChevronLeft,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    ) { Text("上步") }

                    Button(
                        modifier = Modifier
                            .weight(0.75f)
                            .height(50.dp),
                        onClick = { state.pauseCookingSession() },
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlSubtle,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                        leadingIcon = {
                            Icon(
                                painter = KitchenIcons.PauseCircle,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                    ) { Text("暂离") }

                    if (isLastStep) {
                        Button(
                            modifier = Modifier
                                .weight(1.2f)
                                .height(50.dp),
                            onClick = { state.completeCurrentDishCheckIn() },
                            size = ButtonDefaults.Regular,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.SageBright,
                                contentColor = KitchenColors.InkDark,
                            ),
                            leadingIcon = {
                                Icon(
                                    painter = KitchenIcons.CheckMark,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                            },
                        ) { Text("完成出锅", fontWeight = FontWeight.Bold) }
                    } else {
                        Button(
                            modifier = Modifier
                                .weight(1.2f)
                                .height(50.dp),
                            onClick = { state.moveGuideStep(+1) },
                            size = ButtonDefaults.Regular,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.PearlPrimary,
                                contentColor = KitchenColors.InkDark,
                            ),
                            trailingIcon = {
                                Icon(
                                    painter = KitchenIcons.ChevronRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        ) { Text("下步", fontWeight = FontWeight.Bold) }
                    }
                }

                // AI Quick Rescue Chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SampleRecipes.copilotQuickQuestions.take(2).forEach { q ->
                        ButtonChip(
                            label = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painter = KitchenIcons.SparkleAi,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(q)
                                }
                            },
                            onClick = { state.askCopilotQuestion(q) },
                        )
                    }
                }

                val latestQa = state.copilotHistory.firstOrNull()
                if (state.copilotStreamingDraft.isNotBlank()) {
                    Text(
                        text = state.copilotStreamingDraft,
                        style = PicoTheme.typography.bodySmall,
                        color = KitchenColors.adaptiveIce(),
                        fontWeight = FontWeight.Medium,
                    )
                } else if (latestQa != null && latestQa.recipeTitle == recipe.title) {
                    Text(
                        text = latestQa.answer,
                        style = PicoTheme.typography.bodySmall,
                        color = KitchenColors.adaptiveIce(),
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        PicoCornerResizeHandleOverlay(
            modifier = Modifier.align(Alignment.BottomEnd).zOffset { 24f },
            cornerRadius = KitchenRadii.Panel,
            accentColor = animatedAccent,
            currentScale = state.mrStepScale,
            minScale = 0.70f,
            maxScale = 1.85f,
            onResizeDeltaScale = onCornerResizeDrag,
        )
    }
}

@Composable
private fun MrFloatingVideoPanelContent(
    state: CookingStateHolder,
    onHeightMeasuredPx: (Int) -> Unit,
    onCornerResizeDrag: (Float) -> Unit,
) {
    val recipe = state.activeGuideRecipe ?: return
    val step = state.activeGuideStep ?: return
    val context = LocalContext.current
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val animatedAccent by animateColorAsState(
        targetValue = dishPalette.accent,
        animationSpec = tween(550),
        label = "MrVideoAccent",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightMeasuredPx(it.height) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .mrReadablePanelSurface(cornerRadius = 24.dp, accentRim = animatedAccent)
                .pointerInput(context, state) {
                    detectSpatialScaleGesture(context) { event ->
                        val delta = event.scaleValue
                        if (delta.isFinite() && delta > 0f) {
                            state.mrVideoScale = (state.mrVideoScale * delta).coerceIn(0.65f, 2.35f)
                        }
                    }
                }
                .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = KitchenIcons.VideoWindow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = animatedAccent,
                    )
                    Text(
                        text = "${recipe.title} · 实操画面",
                        style = PicoTheme.typography.labelLarge,
                        color = PicoTheme.colorScheme.labelPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.isStepAbLoopEnabled) {
                        Text(
                            text = "单步循环",
                            style = PicoTheme.typography.bodyTiny,
                            color = KitchenColors.adaptiveSage(),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(
                        onClick = { state.isMrFloatingVideoVisible = false },
                        size = IconButtonDefaults.Small,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = KitchenColors.GlassControlSubtle,
                            contentColor = PicoTheme.colorScheme.labelSecondary,
                        ),
                    ) {
                        Icon(
                            painter = KitchenIcons.ChevronDown,
                            contentDescription = "隐藏视频",
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            StepVisualCard(
                recipe = recipe,
                step = step,
                state = state,
                videoHeight = 248.dp,
                compactControls = true,
                isPlaybackActive = state.isInMrStage &&
                    state.isMrFloatingVideoVisible &&
                    !state.isCookingSessionPaused,
                inMrDarkSurface = false,
            )
        }

        PicoCornerResizeHandleOverlay(
            modifier = Modifier.align(Alignment.BottomEnd).zOffset { 24f },
            cornerRadius = 24.dp,
            accentColor = animatedAccent,
            currentScale = state.mrVideoScale,
            minScale = 0.65f,
            maxScale = 2.35f,
            onResizeDeltaScale = onCornerResizeDrag,
        )
    }
}

@Composable
private fun PicoCornerResizeHandleOverlay(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    accentColor: Color = Color.White,
    currentScale: Float = 1.0f,
    minScale: Float = 0.65f,
    maxScale: Float = 2.35f,
    onResizeDeltaScale: (Float) -> Unit,
) {
    val context = LocalContext.current
    var dragPulseToken by remember { mutableIntStateOf(0) }
    var isActivelyResizing by remember { mutableStateOf(false) }

    LaunchedEffect(dragPulseToken) {
        if (dragPulseToken > 0) {
            isActivelyResizing = true
            delay(420L)
            isActivelyResizing = false
        }
    }

    val atMin = currentScale <= minScale + 0.02f
    val atMax = currentScale >= maxScale - 0.02f
    val haloColor = when {
        isActivelyResizing && (atMin || atMax) -> KitchenColors.RoseAlert
        isActivelyResizing -> accentColor
        else -> Color.White.copy(alpha = 0.45f)
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomEnd,
    ) {
        if (isActivelyResizing && (atMin || atMax)) {
            Box(
                modifier = Modifier
                    .padding(end = 46.dp, bottom = 12.dp)
                    .background(Color(0xD6101622), RoundedCornerShape(KitchenRadii.Pill))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (atMin) "最小" else "最大",
                    style = PicoTheme.typography.bodyTiny,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Box(
            modifier = Modifier
                .size(42.dp)
                .spatialHoverEffect { ctx ->
                    animation(spring(dampingRatio = 0.84f, stiffness = 1200f, delayMillis = 0)) {
                        alpha(if (ctx.isActive || isActivelyResizing) 1.0f else 0.25f)
                        scale(if (ctx.isActive || isActivelyResizing) 1.12f else 0.96f, origin = TransformOrigin(1f, 1f))
                    }
                }
                .pointerInput(context) {
                    detectSpatialDragGesture(context) { event ->
                        dragPulseToken++
                        val diagPx = (event.dragAmount.x + event.dragAmount.y) * 0.5f
                        onResizeDeltaScale(diagPx / 380f)
                    }
                }
                .drawBehind {
                    val inset = 6.dp.toPx()
                    val arcRadius = (cornerRadius.toPx() - 4.dp.toPx()).coerceIn(12f, size.minDimension * 0.52f)
                    val arcDiameter = arcRadius * 2f
                    val arcTopLeft = Offset(size.width - inset - arcDiameter, size.height - inset - arcDiameter)

                    drawArc(
                        color = haloColor.copy(alpha = if (isActivelyResizing) 0.85f else 0.48f),
                        startAngle = 8f,
                        sweepAngle = 74f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = Size(arcDiameter, arcDiameter),
                        style = Stroke(width = (if (isActivelyResizing) 4.dp else 3.dp).toPx(), cap = StrokeCap.Round),
                    )
                },
        )
    }
}

/**
 * Expandable 2D Spatial Clock Icon & Timer Panel:
 * - Collapsed: crisp 2D frosted-glass alarm clock icon tile (live ticking dial + countdown); tap to expand.
 * - Expanded: clean frosted-glass timer panel (`Slider` + `1m/3m/5m/10m`, or live controls with collapse/delete).
 */
@Composable
private fun MrClockDialCard(
    slotIndex: Int,
    timer: KitchenTimerItem?,
    isExpanded: Boolean,
    onHeightMeasuredPx: (Int) -> Unit,
    onToggleExpand: () -> Unit,
    state: CookingStateHolder,
) {
    val dishPalette = DishThemeExtractor.paletteFor(state.activeGuideRecipe)
    val dishTextColor = dishPalette.adaptiveTextColor()
    val showFullCard = isExpanded || (timer?.isRinging == true) || (timer?.status == TimerRiskStatus.OVERTIME)

    if (!showFullCard) {
        val pillAccent = when {
            timer == null -> dishPalette.accent
            timer.isWarningSoon -> KitchenColors.adaptiveAmber()
            else -> KitchenColors.adaptiveSage()
        }
        val pillTextColor = when {
            timer == null -> dishTextColor
            timer.isWarningSoon -> KitchenColors.adaptiveAmber()
            else -> KitchenColors.adaptiveSage()
        }
        val iconShape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .width(96.dp)
                .onSizeChanged { onHeightMeasuredPx(it.height) }
                .clip(iconShape)
                .backgroundMaterial(
                    enable = true,
                    style = Material.Regular,
                    highlight = MaterialHighlight.Visible,
                )
                .mrGlassSpecularOverlay(cornerRadius = 24.dp, accentRim = pillAccent)
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Canvas(modifier = Modifier.size(48.dp)) {
                val c = Offset(size.width * 0.50f, size.height * 0.56f)
                val r = size.minDimension * 0.37f
                val strokePx = 2.6.dp.toPx()

                // Twin curved alarm bells + top stem
                drawArc(
                    color = pillTextColor.copy(alpha = 0.78f),
                    startAngle = 195f,
                    sweepAngle = 78f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.11f, size.height * 0.08f),
                    size = Size(size.width * 0.25f, size.height * 0.22f),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                drawArc(
                    color = pillTextColor.copy(alpha = 0.78f),
                    startAngle = -93f,
                    sweepAngle = 78f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.64f, size.height * 0.08f),
                    size = Size(size.width * 0.25f, size.height * 0.22f),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                drawLine(
                    color = pillTextColor.copy(alpha = 0.65f),
                    start = Offset(c.x, c.y - r - strokePx * 1.4f),
                    end = Offset(c.x, c.y - r),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )

                // Outer dial track
                drawCircle(
                    color = pillTextColor.copy(alpha = 0.22f),
                    radius = r,
                    center = c,
                    style = Stroke(width = 2.4.dp.toPx()),
                )

                // Active circular countdown sweep
                if (timer != null) {
                    val arcTopLeft = Offset(c.x - r, c.y - r)
                    drawArc(
                        color = pillTextColor,
                        startAngle = -90f,
                        sweepAngle = 360f * timer.progressFraction.coerceIn(0.03f, 1f),
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // 12 crisp radial ticks
                for (i in 0 until 12) {
                    val deg = i * 30.0 - 90.0
                    val rad = Math.toRadians(deg)
                    val isCardinal = i % 3 == 0
                    val outerR = r * 0.84f
                    val innerR = r * if (isCardinal) 0.62f else 0.71f
                    drawLine(
                        color = pillTextColor.copy(alpha = if (isCardinal) 0.82f else 0.40f),
                        start = Offset(
                            c.x + (cos(rad) * innerR).toFloat(),
                            c.y + (sin(rad) * innerR).toFloat(),
                        ),
                        end = Offset(
                            c.x + (cos(rad) * outerR).toFloat(),
                            c.y + (sin(rad) * outerR).toFloat(),
                        ),
                        strokeWidth = if (isCardinal) 1.7.dp.toPx() else 1.1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Clock hands
                val handStroke = 2.0.dp.toPx()
                if (timer == null) {
                    // Classic balanced 10:10 idle hands
                    val hourRad = Math.toRadians(-150.0)
                    val minRad = Math.toRadians(-30.0)
                    drawLine(
                        color = pillTextColor,
                        start = c,
                        end = Offset(c.x + (cos(hourRad) * r * 0.46f).toFloat(), c.y + (sin(hourRad) * r * 0.46f).toFloat()),
                        strokeWidth = handStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = pillTextColor,
                        start = c,
                        end = Offset(c.x + (cos(minRad) * r * 0.64f).toFloat(), c.y + (sin(minRad) * r * 0.64f).toFloat()),
                        strokeWidth = handStroke,
                        cap = StrokeCap.Round,
                    )
                } else {
                    val minHandDeg = -90.0 + ((timer.remainingSeconds / 60f) % 60f) * 6.0
                    val secHandDeg = -90.0 + (timer.remainingSeconds % 60) * 6.0
                    val minRad = Math.toRadians(minHandDeg)
                    val secRad = Math.toRadians(secHandDeg)
                    drawLine(
                        color = pillTextColor,
                        start = c,
                        end = Offset(c.x + (cos(minRad) * r * 0.48f).toFloat(), c.y + (sin(minRad) * r * 0.48f).toFloat()),
                        strokeWidth = handStroke,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = pillTextColor.copy(alpha = 0.85f),
                        start = c,
                        end = Offset(c.x + (cos(secRad) * r * 0.66f).toFloat(), c.y + (sin(secRad) * r * 0.66f).toFloat()),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                drawCircle(color = pillTextColor, radius = 2.4.dp.toPx(), center = c)
            }

            if (timer == null) {
                Text(
                    text = "定时",
                    style = PicoTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = pillTextColor,
                )
            } else {
                Text(
                    text = if (timer.status == TimerRiskStatus.PAUSED) {
                        "⏸ ${TimeFormat.formatClock(timer.remainingSeconds)}"
                    } else {
                        TimeFormat.formatClock(timer.remainingSeconds)
                    },
                    style = PicoTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = pillTextColor,
                    maxLines = 1,
                )
            }
        }
        return
    }

    val shape = RoundedCornerShape(24.dp)
    if (timer == null) {
        var draftSec by remember { mutableIntStateOf(180) }
        Column(
            modifier = Modifier
                .width(292.dp)
                .onSizeChanged { onHeightMeasuredPx(it.height) }
                .clip(shape)
                .backgroundMaterial(
                    enable = true,
                    style = Material.Regular,
                    highlight = MaterialHighlight.Visible,
                )
                .mrGlassSpecularOverlay(cornerRadius = 24.dp, accentRim = dishPalette.accent)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = KitchenIcons.TimerClock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = dishTextColor,
                    )
                    Text(
                        text = TimeFormat.formatClock(draftSec),
                        style = PicoTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = dishTextColor,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            state.startTimerInMrSlot(slotIndex, "计时器", draftSec)
                            if (slotIndex in state.mrExpandedClockSlots) {
                                onToggleExpand()
                            }
                        },
                        size = IconButtonDefaults.Small,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) {
                        Icon(
                            painter = KitchenIcons.PlayTriangle,
                            contentDescription = "开始计时",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = onToggleExpand,
                        size = IconButtonDefaults.Small,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = KitchenColors.GlassControlSubtle,
                            contentColor = PicoTheme.colorScheme.labelSecondary,
                        ),
                    ) {
                        Icon(
                            painter = KitchenIcons.ChevronDown,
                            contentDescription = "收起面板",
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            Slider(
                value = draftSec.coerceAtMost(1800).toFloat(),
                onValueChange = { raw ->
                    draftSec = ((raw / 10f).roundToInt() * 10).coerceIn(10, 1800)
                },
                valueRange = 10f..1800f,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                listOf(60 to "1m", 180 to "3m", 300 to "5m", 600 to "10m").forEach { (sec, label) ->
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = { draftSec = sec },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) { Text(label) }
                }
            }
        }
        return
    }

    val accent = when {
        timer.isRinging || timer.status == TimerRiskStatus.OVERTIME -> KitchenColors.adaptiveRose()
        timer.isWarningSoon -> KitchenColors.adaptiveAmber()
        else -> KitchenColors.adaptiveSage()
    }

    Column(
        modifier = Modifier
            .width(292.dp)
            .onSizeChanged { onHeightMeasuredPx(it.height) }
            .clip(shape)
            .backgroundMaterial(
                enable = true,
                style = Material.Regular,
                highlight = MaterialHighlight.Visible,
            )
            .mrGlassSpecularOverlay(cornerRadius = 24.dp, accentRim = accent)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = KitchenIcons.TimerClock,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = accent,
                )
                Text(
                    text = timer.label,
                    style = PicoTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SymbolicCircularProgressIndicator(
                    progress = { timer.progressFraction },
                    progressSymbol = {
                        Text(
                            text = "${(timer.progressFraction * 100).toInt()}%",
                            style = PicoTheme.typography.bodyTiny,
                        )
                    },
                )
                if (!timer.isRinging && timer.status != TimerRiskStatus.OVERTIME) {
                    IconButton(
                        onClick = onToggleExpand,
                        size = IconButtonDefaults.Small,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = KitchenColors.GlassControlSubtle,
                            contentColor = PicoTheme.colorScheme.labelSecondary,
                        ),
                    ) {
                        Icon(
                            painter = KitchenIcons.ChevronDown,
                            contentDescription = "收起面板",
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = TimeFormat.formatClock(timer.remainingSeconds),
            style = PicoTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            listOf(-60 to "-1m", -10 to "-10s", +10 to "+10s", +60 to "+1m").forEach { (delta, lbl) ->
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { state.adjustTimerSeconds(timer.id, delta) },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlSubtle,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) { Text(lbl) }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (timer.isRinging) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { state.acknowledgeTimerAlarm(timer.id) },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.PearlPrimary,
                        contentColor = KitchenColors.InkDark,
                    ),
                    leadingIcon = {
                        Icon(
                            painter = KitchenIcons.CheckMark,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                ) {
                    Text("我知道了", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { state.togglePauseTimer(timer.id) },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                    leadingIcon = {
                        Icon(
                            painter = if (timer.status == TimerRiskStatus.PAUSED) {
                                KitchenIcons.PlayTriangle
                            } else {
                                KitchenIcons.PauseBars
                            },
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                    },
                ) {
                    Text(if (timer.status == TimerRiskStatus.PAUSED) "继续" else "暂停")
                }
            }

            IconButton(
                onClick = { state.removeTimer(timer.id) },
                size = IconButtonDefaults.Small,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = KitchenColors.GlassControlSubtle,
                    contentColor = PicoTheme.colorScheme.labelSecondary,
                ),
            ) {
                Icon(
                    painter = KitchenIcons.TrashBin,
                    contentDescription = "删除计时器",
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun MrControlDockContent(
    state: CookingStateHolder,
    onRequestGesturePermission: () -> Unit,
    onToggleWallSnap: () -> Unit,
    onExitMr: () -> Unit,
) {
    val dishPalette = DishThemeExtractor.paletteFor(state.activeGuideRecipe)
    val dishTextColor = dishPalette.adaptiveTextColor()
    val audioEffectPlayer = LocalAudioEffectPlayer.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .mrReadablePanelSurface(cornerRadius = KitchenRadii.Pill, accentRim = dishPalette.accent)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockIconToggle(
            icon = if (state.isMrLayoutLocked) KitchenIcons.LockClosed else KitchenIcons.LockOpen,
            label = if (state.isMrLayoutLocked) "已锁" else "摆位",
            active = state.isMrLayoutLocked,
            activeTint = dishTextColor,
            onClick = { state.isMrLayoutLocked = !state.isMrLayoutLocked },
        )

        val needsGestureAuth = state.isMrHandGestureEnabled && !state.isMrHandPermissionGranted
        DockIconToggle(
            icon = KitchenIcons.HandGesture,
            label = if (needsGestureAuth) "待授权" else "手势",
            active = state.isMrHandGestureEnabled,
            activeTint = if (needsGestureAuth) KitchenColors.adaptiveAmber() else KitchenColors.adaptiveSage(),
            onClick = {
                if (needsGestureAuth) {
                    onRequestGesturePermission()
                    runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                } else {
                    val next = !state.isMrHandGestureEnabled
                    state.isMrHandGestureEnabled = next
                    runCatching {
                        audioEffectPlayer.playSystem(
                            if (next) SpatialSoundEffect.StateOn else SpatialSoundEffect.StateOff,
                        )
                    }
                }
            },
        )

        DockIconToggle(
            icon = KitchenIcons.VideoWindow,
            label = "视频",
            active = state.isMrFloatingVideoVisible,
            activeTint = dishTextColor,
            onClick = { state.isMrFloatingVideoVisible = !state.isMrFloatingVideoVisible },
        )

        DockIconToggle(
            icon = KitchenIcons.ResetCenter,
            label = if (state.isMrWallSnapEnabled) "挂墙中" else "挂墙",
            active = state.isMrWallSnapEnabled,
            activeTint = KitchenColors.adaptiveSage(),
            onClick = onToggleWallSnap,
        )

        DockIconToggle(
            icon = KitchenIcons.Checklist,
            label = "指引",
            active = state.isMrGestureGuideVisible,
            activeTint = KitchenColors.adaptiveIce(),
            onClick = {
                if (state.isMrGestureGuideVisible) {
                    state.dismissMrGestureGuide()
                } else {
                    state.showMrGestureGuide()
                }
            },
        )

        Button(
            onClick = onExitMr,
            size = ButtonDefaults.Small,
            colors = ButtonDefaults.buttonColors(
                containerColor = KitchenColors.PearlPrimary,
                contentColor = KitchenColors.InkDark,
            ),
            leadingIcon = {
                Icon(
                    painter = KitchenIcons.HomeExit,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
            },
        ) {
            Text("主页", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DockIconToggle(
    icon: androidx.compose.ui.graphics.painter.Painter,
    label: String,
    active: Boolean,
    activeTint: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) KitchenColors.GlassControlFill else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            painter = icon,
            contentDescription = label,
            modifier = Modifier.size(18.dp),
            tint = if (active) activeTint else PicoTheme.colorScheme.labelPrimary,
        )
        Text(
            text = label,
            style = PicoTheme.typography.bodyTiny,
            color = if (active) activeTint else PicoTheme.colorScheme.labelSecondary,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/**
 * Adjustable Wrist-Glance Timer HUD projected above the user's raised wrist.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MrWristTimerHudContent(
    state: CookingStateHolder,
    onUserInteract: () -> Unit,
    onActionToast: (String) -> Unit,
) {
    val recipe = state.activeGuideRecipe
    val step = state.activeGuideStep
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val dishTextColor = dishPalette.adaptiveTextColor()
    val audioEffectPlayer = LocalAudioEffectPlayer.current

    val timers = state.activeTimers
    var selectedTimerId by remember { mutableStateOf<String?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }

    val ringingTimer = timers.firstOrNull { it.isRinging }
    val selectedTimer = remember(timers, selectedTimerId, ringingTimer) {
        when {
            ringingTimer != null -> ringingTimer
            selectedTimerId != null -> timers.firstOrNull { it.id == selectedTimerId }
                ?: state.soonestActiveTimer
                ?: timers.firstOrNull()
            else -> state.soonestActiveTimer ?: timers.firstOrNull()
        }
    }

    LaunchedEffect(timers.isEmpty()) {
        if (timers.isEmpty()) {
            isCreatingNew = false
        }
    }

    val showCreator = isCreatingNew || selectedTimer == null
    val headerAccent = when {
        !showCreator && (selectedTimer!!.isRinging || selectedTimer.status == TimerRiskStatus.OVERTIME) ->
            KitchenColors.adaptiveRose()
        !showCreator && selectedTimer!!.isWarningSoon -> KitchenColors.adaptiveAmber()
        !showCreator -> KitchenColors.adaptiveSage()
        else -> dishPalette.accent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .mrReadablePanelSurface(cornerRadius = 24.dp, accentRim = headerAccent)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        // Header: Wrist Timer title, +New / Back toggle, and Summon-Panels button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = KitchenIcons.AlarmClock,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (showCreator) dishTextColor else headerAccent,
                )
                Text(
                    text = "腕上计时",
                    style = PicoTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PicoTheme.colorScheme.labelPrimary,
                )
                if (recipe != null) {
                    Text(
                        text = "${state.activeGuideStepIndex + 1}/${recipe.steps.size}",
                        style = PicoTheme.typography.bodyTiny,
                        fontWeight = FontWeight.SemiBold,
                        color = dishTextColor,
                        modifier = Modifier
                            .background(KitchenColors.GlassControlSubtle, RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showCreator && timers.isNotEmpty()) {
                    Button(
                        onClick = {
                            onUserInteract()
                            isCreatingNew = false
                            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                        },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) { Text("返回(${timers.size})") }
                } else if (!showCreator && timers.size < MAX_MR_CLOCK_SLOTS) {
                    Button(
                        onClick = {
                            onUserInteract()
                            isCreatingNew = true
                            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                        },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                        leadingIcon = {
                            Icon(
                                painter = KitchenIcons.PlusMark,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                            )
                        },
                    ) { Text("新建") }
                }

                IconButton(
                    onClick = {
                        onUserInteract()
                        state.mrSummonPanelsToken++
                        runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                    },
                    size = IconButtonDefaults.Small,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = KitchenColors.GlassControlSubtle,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) {
                    Icon(
                        painter = KitchenIcons.SummonEye,
                        contentDescription = "召回面板",
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        if (!showCreator && timers.size > 1) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                timers.take(MAX_MR_CLOCK_SLOTS).forEachIndexed { idx, item ->
                    val isSelected = item.id == selectedTimer!!.id
                    val pillColor = when {
                        item.isRinging || item.status == TimerRiskStatus.OVERTIME -> KitchenColors.adaptiveRose()
                        isSelected -> KitchenColors.InkDark
                        else -> PicoTheme.colorScheme.labelPrimary
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) KitchenColors.PearlPrimary else KitchenColors.GlassControlSubtle,
                            )
                            .clickable {
                                onUserInteract()
                                selectedTimerId = item.id
                                runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${idx + 1}. ${TimeFormat.formatClock(item.remainingSeconds)}",
                            style = PicoTheme.typography.bodyTiny,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = pillColor,
                        )
                    }
                }
            }
        }

        if (showCreator) {
            val existingStepTimer = state.findTimerForStep(recipe?.id, step?.index)
            val canBindCurrentStep = recipe != null && step != null && existingStepTimer == null
            val defaultSec = remember(recipe?.id, step?.index, canBindCurrentStep) {
                if (canBindCurrentStep) step!!.durationSeconds.coerceIn(10, 3600) else 180
            }
            var draftSec by remember(recipe?.id, step?.index, isCreatingNew) {
                mutableIntStateOf(defaultSec)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (canBindCurrentStep) "本步：${step!!.title}" else "新建腕上定时",
                        style = PicoTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PicoTheme.colorScheme.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "滑动或点按按钮调节时长",
                        style = PicoTheme.typography.bodyTiny,
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                }
                Text(
                    text = TimeFormat.formatClock(draftSec),
                    style = PicoTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = dishTextColor,
                )
            }

            Slider(
                value = draftSec.coerceAtMost(1800).toFloat(),
                onValueChange = { raw ->
                    onUserInteract()
                    draftSec = ((raw / 10f).roundToInt() * 10).coerceIn(10, 1800)
                },
                valueRange = 10f..1800f,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                listOf(-60 to "-1分", -30 to "-30s", +30 to "+30s", +60 to "+1分").forEach { (delta, lbl) ->
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onUserInteract()
                            draftSec = (draftSec + delta).coerceIn(10, 7200)
                            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                        },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlSubtle,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) { Text(lbl) }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                listOf(60 to "1m", 180 to "3m", 300 to "5m", 600 to "10m").forEach { (sec, lbl) ->
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onUserInteract()
                            draftSec = sec
                            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                        },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (draftSec == sec) KitchenColors.GlassControlFill else KitchenColors.GlassControlSubtle,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) { Text(lbl) }
                }
            }

            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                onClick = {
                    onUserInteract()
                    if (canBindCurrentStep) {
                        state.startCurrentStepTimer(durationOverrideSeconds = draftSec)
                    } else {
                        state.startNamedTimer(
                            label = "腕上计时",
                            durationSeconds = draftSec,
                        )
                    }
                    isCreatingNew = false
                    runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateSuccess) }
                    onActionToast("腕上计时已开启 · ${TimeFormat.formatClock(draftSec)}")
                },
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.PearlPrimary,
                    contentColor = KitchenColors.InkDark,
                ),
                leadingIcon = {
                    Icon(
                        painter = KitchenIcons.PlayTriangle,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                },
            ) {
                Text("开始计时", fontWeight = FontWeight.Bold)
            }
        } else {
            val active = selectedTimer!!
            val timerAccent = when {
                active.isRinging || active.status == TimerRiskStatus.OVERTIME -> KitchenColors.adaptiveRose()
                active.isWarningSoon -> KitchenColors.adaptiveAmber()
                else -> KitchenColors.adaptiveSage()
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = active.label,
                        style = PicoTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = PicoTheme.colorScheme.labelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            active.isRinging -> "到点响铃中"
                            active.status == TimerRiskStatus.OVERTIME -> "已超时"
                            active.status == TimerRiskStatus.PAUSED -> "已暂停"
                            active.isWarningSoon -> "即将到点"
                            else -> "运行中"
                        },
                        style = PicoTheme.typography.bodyTiny,
                        color = timerAccent,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = TimeFormat.formatClock(active.remainingSeconds),
                        style = PicoTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = timerAccent,
                    )
                    SymbolicCircularProgressIndicator(
                        progress = { active.progressFraction },
                        progressSymbol = {
                            Text(
                                text = "${(active.progressFraction * 100).toInt()}%",
                                style = PicoTheme.typography.bodyTiny,
                            )
                        },
                    )
                }
            }

            // Direct +/- Time Adjustment on Wrist
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                listOf(-60 to "-1分", -30 to "-30s", +30 to "+30s", +60 to "+1分").forEach { (delta, lbl) ->
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onUserInteract()
                            state.adjustTimerSeconds(active.id, delta)
                            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                        },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlSubtle,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) { Text(lbl) }
                }
            }

            // Control Row: Pause/Resume + Reset + Delete (or Silence + +1m + Delete when ringing)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (active.isRinging) {
                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        onClick = {
                            onUserInteract()
                            state.acknowledgeTimerAlarm(active.id)
                            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateSuccess) }
                            onActionToast("闹钟已停响")
                        },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) { Text("停响", fontWeight = FontWeight.Bold) }

                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        onClick = {
                            onUserInteract()
                            state.adjustTimerSeconds(active.id, 60)
                            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                            onActionToast("已加时 1 分钟")
                        },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) { Text("+1分") }
                } else {
                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        onClick = {
                            onUserInteract()
                            state.togglePauseTimer(active.id)
                            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                        },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                        leadingIcon = {
                            Icon(
                                painter = if (active.status == TimerRiskStatus.PAUSED) {
                                    KitchenIcons.PlayTriangle
                                } else {
                                    KitchenIcons.PauseBars
                                },
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                            )
                        },
                    ) {
                        Text(if (active.status == TimerRiskStatus.PAUSED) "继续" else "暂停")
                    }

                    Button(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        onClick = {
                            onUserInteract()
                            state.resetTimer(active.id)
                            runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                            onActionToast("已重置计时")
                        },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlSubtle,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                        leadingIcon = {
                            Icon(
                                painter = KitchenIcons.UndoArrow,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                            )
                        },
                    ) { Text("重置") }
                }

                IconButton(
                    onClick = {
                        onUserInteract()
                        state.removeTimer(active.id)
                        runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                    },
                    size = IconButtonDefaults.Small,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = KitchenColors.GlassControlSubtle,
                        contentColor = PicoTheme.colorScheme.labelSecondary,
                    ),
                ) {
                    Icon(
                        painter = KitchenIcons.TrashBin,
                        contentDescription = "删除计时器",
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

/**
 * Unified camera-attached HUD capsule (invisible when idle):
 * Priority: 1) Active Ringing Alarm Alert, 2) Gesture Priming Bar, 3) Gesture Confirmation, 4) Global MR Toast + Undo.
 */
@Composable
private fun MrGestureFeedbackCapsule(
    priming: GesturePrimingState,
    confirmBanner: Pair<String, Boolean>?,
    state: CookingStateHolder,
) {
    val ringingTimer = state.activeTimers.firstOrNull { it.isRinging }
    val globalToast = state.statusBannerMessage

    if (ringingTimer == null &&
        confirmBanner == null &&
        priming.kind == GesturePrimingKind.NONE &&
        globalToast.isBlank()
    ) {
        Box(modifier = Modifier.size(1.dp))
        return
    }

    val dishPalette = DishThemeExtractor.paletteFor(state.activeGuideRecipe)
    val pillShape = RoundedCornerShape(KitchenRadii.Pill)

    if (ringingTimer != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .backgroundMaterial(enable = true, style = Material.Regular, highlight = MaterialHighlight.Visible)
                .mrReadablePill(cornerRadius = KitchenRadii.Pill, accentRim = KitchenColors.adaptiveRose())
                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = KitchenIcons.TimerClock,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = KitchenColors.adaptiveRose(),
                )
                Text(
                    text = "「${ringingTimer.label}」到点！竖大拇指或点此停响",
                    style = PicoTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = { state.acknowledgeTimerAlarm(ringingTimer.id) },
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.PearlPrimary,
                    contentColor = KitchenColors.InkDark,
                ),
            ) {
                Text("停响", fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val accent = when {
        confirmBanner != null -> if (confirmBanner.second) KitchenColors.adaptiveSage() else dishPalette.adaptiveTextColor()
        priming.kind == GesturePrimingKind.RIGHT_THUMBS_UP_NEXT -> KitchenColors.adaptiveSage()
        priming.kind == GesturePrimingKind.LEFT_THUMBS_UP_PREV -> dishPalette.adaptiveTextColor()
        priming.kind == GesturePrimingKind.THUMBS_UP_SILENCE_ALARM -> KitchenColors.adaptiveRose()
        priming.kind == GesturePrimingKind.WRIST_TIMER_HUD -> KitchenColors.adaptiveIce()
        else -> KitchenColors.adaptiveIce()
    }
    val iconPainter = when {
        confirmBanner != null -> KitchenIcons.CheckMark
        priming.kind == GesturePrimingKind.RIGHT_THUMBS_UP_NEXT -> KitchenIcons.ThumbsUp
        priming.kind == GesturePrimingKind.LEFT_THUMBS_UP_PREV -> KitchenIcons.ThumbsUp
        priming.kind == GesturePrimingKind.THUMBS_UP_SILENCE_ALARM -> KitchenIcons.ThumbsUp
        priming.kind == GesturePrimingKind.WRIST_TIMER_HUD -> KitchenIcons.AlarmClock
        else -> KitchenIcons.SparkleAi
    }
    val displayText = confirmBanner?.first
        ?: if (priming.kind != GesturePrimingKind.NONE) priming.label else globalToast

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .backgroundMaterial(enable = true, style = Material.Regular, highlight = MaterialHighlight.Visible)
            .mrReadablePill(cornerRadius = KitchenRadii.Pill, accentRim = accent)
            .padding(horizontal = 15.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = iconPainter,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = accent,
                )
                Text(
                    text = displayText,
                    style = PicoTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (confirmBanner == null && priming.kind == GesturePrimingKind.NONE) {
                val undoLbl = state.toastUndoLabel
                if (undoLbl != null && state.toastUndoAction != null) {
                    Button(
                        onClick = { state.triggerToastUndo() },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) { Text(undoLbl, fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        if (confirmBanner == null && priming.kind != GesturePrimingKind.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(pillShape)
                    .background(KitchenColors.GlassControlSubtle),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(priming.progress.coerceIn(0.04f, 1f))
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(accent),
                )
            }
        }
    }
}

private fun createOpticalCrystalGrabBar(
    barWidthMeters: Float,
    localOffset: Vector3,
): Entity {
    val visualMesh = MeshResource.createBox(Vector3(barWidthMeters, 0.011f, 0.012f), 0.0055f)
    val mat = PhysicallyBasedMaterial.create(BlendingMode.TRANSPARENT).apply {
        setBaseColor(Color4.fromLinearHex("E8EEF6FF"))
        setOpacity(0.36f)
        setRoughness(0.08f)
        setMetallic(0.10f)
        setEmissiveColor(Color4.fromLinearHex("1A2432FF"))
    }
    val barEntity = ModelEntity(visualMesh, mat).apply {
        setName("OpticalCrystalGrabHandle")
        components[TransformComponent::class.java]?.setPosition(localOffset)
    }
    // Compact collider strictly beneath the panel so it never intercepts bottom panel buttons
    attachEnlargedPinchCollider(barEntity, Vector3(barWidthMeters + 0.06f, 0.055f, 0.045f))
    return barEntity
}

private fun createWallDockLightRail(
    widthMeters: Float,
    localOffset: Vector3,
): Entity {
    val mesh = MeshResource.createBox(Vector3(widthMeters, 0.004f, 0.005f), 0.002f)
    val mat = PhysicallyBasedMaterial.create(BlendingMode.TRANSPARENT).apply {
        setBaseColor(Color4.fromLinearHex("68D3A0FF"))
        setOpacity(0.38f)
        setRoughness(0.08f)
        setEmissiveColor(Color4.fromLinearHex("42A878FF"))
    }
    return ModelEntity(mesh, mat).apply {
        setName("WallDockOpticalRail")
        components[TransformComponent::class.java]?.setPosition(localOffset)
        enabled = false
    }
}

private fun attachEnlargedPinchCollider(entity: Entity, fullExtentsMeters: Vector3) {
    entity.components.set(
        CollisionComponent(
            collisionShape = listOf(ShapeResource.createBox(fullExtentsMeters)),
            physicsMaterial = PhysicsMaterialResource(),
        ),
    )
    entity.components.set(InteractableComponent())
    entity.components.set(HoverEffectComponent())
}
