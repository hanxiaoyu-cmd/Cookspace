package com.pico.cookassistant.ui.mr

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.pico.cookassistant.content.MAIN_WINDOW_CONTAINER_ID
import com.pico.cookassistant.data.local.SampleRecipes
import com.pico.cookassistant.domain.TimeFormat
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
import com.pico.cookassistant.ui.components.StepVisualCard
import com.pico.cookassistant.ui.theme.DishThemeExtractor
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.mrGlassSpecularOverlay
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
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SymbolicCircularProgressIndicator
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.ToggleableChip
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
import com.pico.spatial.ui.platform.Material
import com.pico.spatial.ui.platform.MaterialHighlight
import com.pico.spatial.ui.platform.SpatialSoundEffect
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val MAX_MR_CLOCK_SLOTS = 4
private const val PANEL_ID_HOLO_STEP = "mr-holo-step-panel"
private const val PANEL_ID_FLOATING_VIDEO = "mr-floating-video-panel"
private const val PANEL_ID_INGREDIENT_BOWL = "mr-ingredient-bowl-panel"
private const val PANEL_ID_CONTROL_DOCK = "mr-control-dock-panel"
private const val PANEL_ID_PALM_HUD = "mr-palm-mini-hud-panel"
private const val PANEL_ID_GESTURE_FEEDBACK = "mr-gesture-feedback-panel"
private const val PERM_HAND_TRACKING = "com.picovr.permission.HAND_TRACKING"
private const val REQ_HAND_TRACKING = 6021
private const val ASSET_CLOCK_GLB = "asset://mr_clock_timer.glb"
private const val ASSET_BOWL_GLB = "asset://mr_ingredient_bowl.glb"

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

private enum class ClockVisualMode(
    val ringHex: String,
    val emissiveHex: String,
    val showRing: Boolean,
) {
    IDLE("90C8F2FF", "183246FF", false),
    RUNNING("42D492FF", "186E48FF", true),
    WARNING("F5B542FF", "8C5B0EFF", true),
    RINGING("FF5C72FF", "B81D34FF", true),
}

private class ClockBeaconRig(val slotIndex: Int) {
    val groupRoot = Entity().apply { setName("ClockBeaconSlot_$slotIndex") }
    val modelPivot = Entity().apply { setName("ClockModelPivot_$slotIndex") }
    var loadedModelEntity: Entity? = null
    var statusRingEntity: Entity? = null
    var contactHaloRing: Entity? = null
    var loadedMode: ClockVisualMode? = null
    var boundTimerId: String? = null
}

private class IngredientBowlRig {
    val groupRoot = Entity().apply { setName("IngredientBowlRig") }
    val modelPivot = Entity().apply { setName("IngredientBowlModelPivot") }
    var loadedModelEntity: Entity? = null
    var cardEntity: Entity? = null
    var contactHaloRing: Entity? = null
}

private class KitchenMrSceneOwner {
    var pixelDeltaToMetersConverter: ((Offset3D) -> Vector3)? = null
    var workspaceAnchorRoot: Entity? = null
    var stepRigRoot: Entity? = null
    var stepWallHaloBar: Entity? = null
    var videoRigRoot: Entity? = null
    var videoWallHaloBar: Entity? = null
    var dockRigRoot: Entity? = null
    var handTrackingRoot: Entity? = null
    var palmHudRigRoot: Entity? = null
    var gestureFeedbackRigRoot: Entity? = null
    val clockRigs = Array(MAX_MR_CLOCK_SLOTS) { ClockBeaconRig(it) }
    val ingredientRig = IngredientBowlRig()

    // Invisible background plane catalog for silent drag snapping (zero wireframe meshes rendered!)
    var planeRefRoot: Entity? = null
    val detectedPlanes = ConcurrentHashMap<String, DetectedKitchenPlane>()

    fun isIngredientBowlEntity(hit: Entity?): Boolean {
        var cur = hit
        while (cur != null) {
            if (cur.id == ingredientRig.modelPivot.id) return true
            if (cur.id == ingredientRig.groupRoot.id) return true
            cur = cur.getParent()
        }
        return false
    }

    fun findClockSlot(hit: Entity?): Int? {
        var cur = hit
        while (cur != null) {
            for (clock in clockRigs) {
                if (cur.id == clock.modelPivot.id || cur.id == clock.groupRoot.id) {
                    return clock.slotIndex
                }
            }
            cur = cur.getParent()
        }
        return null
    }

    fun findDraggableRig(hit: Entity?): Pair<String, Entity>? {
        var cur = hit
        while (cur != null) {
            if (cur.id == stepRigRoot?.id) return "step" to stepRigRoot!!
            if (cur.id == videoRigRoot?.id) return "video" to videoRigRoot!!
            if (cur.id == dockRigRoot?.id) return "dock" to dockRigRoot!!
            if (cur.id == ingredientRig.groupRoot.id) return "ingredient" to ingredientRig.groupRoot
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

    /**
     * PICO OS 6 native-style corner pinch-drag resize with elastic boundary damping.
     */
    fun applyCornerScaleDelta(kind: String, scaleDelta: Float, state: CookingStateHolder) {
        if (!scaleDelta.isFinite() || kotlin.math.abs(scaleDelta) < 0.0002f) return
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
                setPosition(Vector3(pos.x + actualDelta * 0.16f, pos.y - actualDelta * 0.11f, pos.z))
            }
            saveRigPose("video", videoRigRoot, next, state.mrVideoWallDocked, state)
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
                setPosition(Vector3(pos.x + actualDelta * 0.15f, pos.y - actualDelta * 0.14f, pos.z))
            }
            saveRigPose("step", stepRigRoot, next, state.mrStepWallDocked, state)
        }
    }

    private fun saveRigPose(
        key: String,
        rig: Entity?,
        scale: Float,
        docked: Boolean,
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
        )
    }

    fun saveAllPoses(state: CookingStateHolder) {
        saveRigPose("step", stepRigRoot, state.mrStepScale, state.mrStepWallDocked, state)
        saveRigPose("video", videoRigRoot, state.mrVideoScale, state.mrVideoWallDocked, state)
        saveRigPose("dock", dockRigRoot, 1.0f, false, state)
        saveRigPose(
            "ingredient",
            ingredientRig.groupRoot,
            1.0f,
            ingredientRig.contactHaloRing?.selfEnabled == true,
            state,
        )
        clockRigs.forEachIndexed { idx, clock ->
            val docked = clock.contactHaloRing?.selfEnabled == true
            saveRigPose("clock_$idx", clock.groupRoot, 1.0f, docked, state)
        }
    }

    fun restoreSavedOrDefaultPoses(state: CookingStateHolder) {
        resetDefaultPoses(state)
        if (state.mrSavedPoses.isEmpty()) return

        state.mrSavedPoses["step"]?.let { p ->
            state.mrStepScale = p.scale.coerceIn(0.70f, 1.85f)
            state.mrStepWallDocked = p.dockedToSurface
            stepWallHaloBar?.enabled = p.dockedToSurface
            stepRigRoot?.components?.get(TransformComponent::class.java)?.apply {
                setPosition(Vector3(p.x, p.y, p.z))
                setEulerAngles(EulerAngles(0f, p.yawDegrees, 0f))
                scaleVector = Vector3(state.mrStepScale, state.mrStepScale, state.mrStepScale)
            }
        }
        state.mrSavedPoses["video"]?.let { p ->
            state.mrVideoScale = p.scale.coerceIn(0.65f, 2.35f)
            state.mrVideoWallDocked = p.dockedToSurface
            videoWallHaloBar?.enabled = p.dockedToSurface
            videoRigRoot?.components?.get(TransformComponent::class.java)?.apply {
                setPosition(Vector3(p.x, p.y, p.z))
                setEulerAngles(EulerAngles(0f, p.yawDegrees, 0f))
                scaleVector = Vector3(state.mrVideoScale, state.mrVideoScale, state.mrVideoScale)
            }
        }
        state.mrSavedPoses["dock"]?.let { p ->
            dockRigRoot?.components?.get(TransformComponent::class.java)?.apply {
                setPosition(Vector3(p.x, p.y, p.z))
                setEulerAngles(EulerAngles(-14f, p.yawDegrees, 0f))
            }
        }
        state.mrSavedPoses["ingredient"]?.let { p ->
            ingredientRig.contactHaloRing?.enabled = p.dockedToSurface
            ingredientRig.groupRoot.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(p.x, p.y, p.z))
                setEulerAngles(EulerAngles(0f, p.yawDegrees, 0f))
            }
        }
        clockRigs.forEachIndexed { idx, clock ->
            state.mrSavedPoses["clock_$idx"]?.let { p ->
                clock.contactHaloRing?.enabled = p.dockedToSurface
                clock.groupRoot.components[TransformComponent::class.java]?.apply {
                    setPosition(Vector3(p.x, p.y, p.z))
                    setEulerAngles(EulerAngles(0f, p.yawDegrees, 0f))
                }
            }
        }
        state.mrSurfaceSnapFeedback = "已恢复摆位"
    }

    fun applyVideoScale(scaleDelta: Float, state: CookingStateHolder) {
        if (!scaleDelta.isFinite() || scaleDelta <= 0f) return
        val next = (state.mrVideoScale * scaleDelta).coerceIn(0.65f, 2.35f)
        state.mrVideoScale = next
        videoRigRoot?.components?.get(TransformComponent::class.java)?.scaleVector = Vector3(next, next, next)
    }

    fun applySpatialDrag(
        hitEntity: Entity?,
        pixels: Offset3D,
        state: CookingStateHolder,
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

        val planeSnapshot = detectedPlanes.values.toList()
        if (kind == "step" || kind == "video") {
            val snapped = PlaneSnapEngine.snapPanelToVerticalWall(
                rawX = rawX,
                rawY = rawY,
                rawZ = rawZ,
                defaultYawDegrees = transform.eulerAngles.yaw,
                planes = planeSnapshot,
            )
            transform.setPosition(Vector3(snapped.x, snapped.y, snapped.z))
            val isDocked = snapped.snappedToPlaneUuid != null
            if (kind == "step") {
                state.mrStepWallDocked = isDocked
                stepWallHaloBar?.enabled = isDocked
            } else {
                state.mrVideoWallDocked = isDocked
                videoWallHaloBar?.enabled = isDocked
            }
            if (isDocked) {
                transform.setEulerAngles(EulerAngles(0f, snapped.yawDegrees, 0f))
                state.mrSurfaceSnapFeedback = "已贴合墙面"
            }
            saveRigPose(
                key = kind,
                rig = rig,
                scale = if (kind == "video") state.mrVideoScale else state.mrStepScale,
                docked = isDocked,
                state = state,
            )
        } else if (kind.startsWith("clock_") || kind == "ingredient") {
            val snapped = PlaneSnapEngine.snapBeaconToHorizontalCountertop(
                rawX = rawX,
                rawY = rawY,
                rawZ = rawZ,
                planes = planeSnapshot,
            )
            transform.setPosition(Vector3(snapped.x, snapped.y, snapped.z))
            val isDocked = snapped.snappedToPlaneUuid != null
            if (kind == "ingredient") {
                ingredientRig.contactHaloRing?.enabled = isDocked
            } else {
                val slot = kind.removePrefix("clock_").toIntOrNull()
                if (slot != null && slot in clockRigs.indices) {
                    clockRigs[slot].contactHaloRing?.enabled = isDocked
                }
            }
            if (isDocked) {
                transform.setEulerAngles(EulerAngles(0f, 0f, 0f))
                state.mrSurfaceSnapFeedback = "已落座台面"
            }
            saveRigPose(kind, rig, 1.0f, isDocked, state)
        } else {
            transform.setPosition(Vector3(rawX, rawY, rawZ))
            saveRigPose(kind, rig, 1.0f, false, state)
        }
    }

    fun resetDefaultPoses(state: CookingStateHolder? = null) {
        stepRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(-0.34f, 0.12f, 0.0f))
            setEulerAngles(EulerAngles(0f, 10f, 0f))
            val s = state?.mrStepScale ?: 1.00f
            scaleVector = Vector3(s, s, s)
        }
        stepWallHaloBar?.enabled = false

        videoRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(0.38f, 0.22f, -0.04f))
            setEulerAngles(EulerAngles(0f, -12f, 0f))
            val s = state?.mrVideoScale ?: 1.10f
            scaleVector = Vector3(s, s, s)
        }
        videoWallHaloBar?.enabled = false

        // 3D Physical Ingredient Bowl resting on the left countertop zone
        ingredientRig.contactHaloRing?.enabled = false
        ingredientRig.groupRoot.components[TransformComponent::class.java]?.apply {
            setPosition(Vector3(-0.46f, -0.24f, 0.08f))
            setEulerAngles(EulerAngles(0f, 12f, 0f))
        }

        // 3D Physical Spatial Kitchen Clocks resting on the right stove zone
        clockRigs.forEachIndexed { idx, clock ->
            clock.contactHaloRing?.enabled = false
            clock.groupRoot.components[TransformComponent::class.java]?.apply {
                setPosition(Vector3(0.32f + idx * 0.24f, -0.20f, 0.06f))
                setEulerAngles(EulerAngles(0f, -8f, 0f))
            }
        }

        dockRigRoot?.components?.get(TransformComponent::class.java)?.apply {
            setPosition(Vector3(0.0f, -0.37f, 0.14f))
            setEulerAngles(EulerAngles(-14f, 0f, 0f))
        }
        state?.mrStepWallDocked = false
        state?.mrVideoWallDocked = false
    }

    fun updatePalmHudTransform(palmHud: PalmHudTransform) {
        val hudRoot = palmHudRigRoot ?: return
        hudRoot.enabled = palmHud.visible
        if (!palmHud.visible) return
        val trackingParent = handTrackingRoot ?: return
        val stagePos = Vector3(palmHud.position.x, palmHud.position.y, palmHud.position.z)
        val localPos = trackingParent.convertPositionFrom(stagePos, null)
        hudRoot.components[TransformComponent::class.java]?.apply {
            setPosition(localPos)
            setEulerAngles(EulerAngles(palmHud.pitchDeg, palmHud.yawDeg, 0f))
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
        runCatching { handTrackingRoot?.destroy(true) }
        runCatching { gestureFeedbackRigRoot?.destroy(true) }
        planeRefRoot = null
        workspaceAnchorRoot = null
        handTrackingRoot = null
        palmHudRigRoot = null
        gestureFeedbackRigRoot = null
        pixelDeltaToMetersConverter = null
    }
}

/**
 * Full-Space MR Kitchen Stage (`StageStyle.Mixed` + `UpperLimbRenderMode.Visible`):
 * - Tangible 3D spatial kitchen objects instead of walls of text:
 *   1) Animated 3D Spatial Kitchen Clocks (real ticking 3D hands + shaking twin bells on alarm!)
 *   2) Tactile 3D Ceramic Ingredient Prep Bowl (tap/drag on countertop to view & tick ingredients!)
 *   3) 3D Heat Flame Ring pulsing with current step's fire intensity
 * - Single-body PICO OS 6 translucent optical glass panels + eye-gaze bottom-right corner pinch resize
 */
@Composable
fun KitchenMRStage() {
    val context = LocalContext.current
    val state = CookingSession.getOrCreate(context)
    val navigator = LocalSpatialNavigator.current
    val audioEffectPlayer = LocalAudioEffectPlayer.current
    val scope = rememberCoroutineScope()
    val owner = remember { KitchenMrSceneOwner() }

    val handTrackingProvider = remember { HandTrackingProvider() }
    val hmdTrackingProvider = remember { HMDTrackingProvider() }
    val latestHandRef = remember { AtomicReference<HandTrackingData?>(null) }
    val latestHmdRef = remember { AtomicReference<HMDTrackingData?>(null) }
    val gestureEngine = remember { KitchenHandGestureEngine() }

    var gesturePrimingState by remember { mutableStateOf(GesturePrimingState()) }
    var gestureConfirmBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var gesturePermissionRequestToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(gestureConfirmBanner) {
        if (gestureConfirmBanner != null) {
            delay(1450L)
            gestureConfirmBanner = null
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

    DisposableEffect(state.isMrHandGestureEnabled) {
        if (!state.isMrHandGestureEnabled) {
            gestureEngine.reset()
            owner.palmHudRigRoot?.enabled = false
            gesturePrimingState = GesturePrimingState()
            onDispose { }
        } else {
            val handListener = DataProvider.DataListener<HandTrackingData> { data -> latestHandRef.set(data) }
            val hmdListener = DataProvider.DataListener<HMDTrackingData> { data -> latestHmdRef.set(data) }
            runCatching {
                handTrackingProvider.addListener(handListener)
                handTrackingProvider.start()
            }
            runCatching {
                hmdTrackingProvider.addListener(hmdListener)
                hmdTrackingProvider.start()
            }
            onDispose {
                runCatching { handTrackingProvider.removeListener(handListener) }
                runCatching { handTrackingProvider.stop() }
                runCatching { hmdTrackingProvider.removeListener(hmdListener) }
                runCatching { hmdTrackingProvider.stop() }
                latestHandRef.set(null)
                latestHmdRef.set(null)
                gestureEngine.reset()
                owner.palmHudRigRoot?.enabled = false
                gesturePrimingState = GesturePrimingState()
            }
        }
    }

    LaunchedEffect(owner, state.isMrHandGestureEnabled) {
        if (!state.isMrHandGestureEnabled) return@LaunchedEffect
        var permPollCounter = 0
        while (isActive && state.isMrHandGestureEnabled) {
            if (!state.isMrHandPermissionGranted) {
                permPollCounter++
                if (permPollCounter % 40 == 0) {
                    state.isMrHandPermissionGranted = ContextCompat.checkSelfPermission(
                        context,
                        PERM_HAND_TRACKING,
                    ) == PackageManager.PERMISSION_GRANTED
                }
            }

            val handData = latestHandRef.get() ?: runCatching { handTrackingProvider.latestData }.getOrNull()
            val hmdData = latestHmdRef.get() ?: runCatching { hmdTrackingProvider.latestData }.getOrNull()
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
                    pinchValue = handData?.leftPinch?.pinchValue ?: 0f,
                    isLeft = true,
                )
                val rightSnap = toSkeletonSnapshot(
                    pose = handData?.right,
                    pinchValue = handData?.rightPinch?.pinchValue ?: 0f,
                    isLeft = false,
                )
                val ringingTargets = owner.collectRingingClockTargets(state)
                val frame = gestureEngine.update(
                    timestampMs = SystemClock.elapsedRealtime(),
                    head = headSnapshot,
                    leftHand = leftSnap,
                    rightHand = rightSnap,
                    ringingClocks = ringingTargets,
                )

                owner.updatePalmHudTransform(frame.palmHud)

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
            delay(25L)
        }
    }

    LaunchedEffect(Unit) {
        state.isInMrStage = true
        runCatching { navigator.minimizeWindowContainer(MAIN_WINDOW_CONTAINER_ID) }
    }

    LaunchedEffect(state.isMrLayoutLocked) {
        if (!state.isMrLayoutLocked) {
            runCatching { PlaneTrackingManager.start() }
        } else {
            runCatching { PlaneTrackingManager.stop() }
        }
    }

    LaunchedEffect(owner) {
        runCatching {
            PlaneTrackingManager.subscribeAnchorUpdate { update ->
                if (PlaneTrackingManager.state != TrackingState.RUNNING) return@subscribeAnchorUpdate
                val pRoot = owner.planeRefRoot ?: return@subscribeAnchorUpdate
                val anchor = update.anchor
                val uuidStr = anchor.anchorUUID.toString()

                when (update.event) {
                    AnchorUpdate.Event.ADDED, AnchorUpdate.Event.UPDATED -> {
                        val pos = pRoot.convertPositionFrom(anchor.transform.position, null)
                        val rotQuat = pRoot.convertRotationFrom(anchor.transform.rotation.toQuat(), null)
                        val normal = computePlaneNormal(anchor.planeOrientation, rotQuat)
                        owner.detectedPlanes[uuidStr] = DetectedKitchenPlane(
                            uuidString = uuidStr,
                            centerX = pos.x,
                            centerY = pos.y,
                            centerZ = pos.z,
                            normalX = normal.x,
                            normalY = normal.y,
                            normalZ = normal.z,
                            extentWidth = anchor.boundingBoxSize.x,
                            extentDepth = anchor.boundingBoxSize.y,
                            semanticLabel = anchor.semantics.toString(),
                        )
                        state.mrDetectedPlaneCount = owner.detectedPlanes.size
                    }
                    AnchorUpdate.Event.REMOVED -> {
                        owner.detectedPlanes.remove(uuidStr)
                        state.mrDetectedPlaneCount = owner.detectedPlanes.size
                    }
                    else -> Unit
                }
            }
        }
    }

    LaunchedEffect(state.mrResetLayoutToken) {
        if (state.mrResetLayoutToken > 0) {
            state.mrSavedPoses.clear()
            state.mrVideoScale = 1.10f
            state.mrStepScale = 1.00f
            owner.resetDefaultPoses(state)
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

    // Sync 3D Ingredient Bowl visibility, lazy-load studio GLB, and toggle floating card
    LaunchedEffect(state.isMrIngredientBowlVisible, state.isMrIngredientCardExpanded) {
        owner.ingredientRig.groupRoot.enabled = state.isMrIngredientBowlVisible
        owner.ingredientRig.cardEntity?.enabled = state.isMrIngredientBowlVisible && state.isMrIngredientCardExpanded
        if (state.isMrIngredientBowlVisible && owner.ingredientRig.loadedModelEntity == null) {
            loadIngredientBowlGlb(owner.ingredientRig)
        }
    }

    val displayedTimers: List<KitchenTimerItem?> = remember(state.activeTimers.size, state.activeTimers.toList()) {
        val active = state.activeTimers.take(MAX_MR_CLOCK_SLOTS)
        List(MAX_MR_CLOCK_SLOTS) { slot -> active.getOrNull(slot) }
    }

    // Bind studio 3D Minimalist Kitchen Timer Clocks to active timers
    LaunchedEffect(displayedTimers) {
        displayedTimers.forEachIndexed { slot, timer ->
            val rig = owner.clockRigs[slot]
            val showSlot = timer != null || (slot == 0 && state.activeTimers.isEmpty())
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

            if (showSlot) {
                if (rig.loadedModelEntity == null) {
                    loadClockTimerGlb(rig)
                }
                val targetMode = when {
                    timer == null -> ClockVisualMode.IDLE
                    timer.isRinging || timer.status == TimerRiskStatus.OVERTIME -> ClockVisualMode.RINGING
                    timer.isWarningSoon -> ClockVisualMode.WARNING
                    timer.status == TimerRiskStatus.RUNNING -> ClockVisualMode.RUNNING
                    else -> ClockVisualMode.IDLE
                }
                if (rig.loadedMode != targetMode) {
                    updateClockStatusRing(rig, targetMode)
                }
            }
        }
    }

    // Refined natural animation: models stay physically grounded & steady, gently vibrating ONLY on alarm!
    LaunchedEffect(owner) {
        var elapsedSec = 0f
        while (isActive) {
            elapsedSec += 0.033f
            owner.clockRigs.forEach { rig ->
                if (rig.groupRoot.selfEnabled) {
                    val rollDeg = if (rig.loadedMode == ClockVisualMode.RINGING) {
                        sin(elapsedSec * 36f) * 6.5f
                    } else {
                        0f
                    }
                    rig.modelPivot.components[TransformComponent::class.java]
                        ?.setEulerAngles(EulerAngles(0f, 84f, rollDeg))
                }
            }
            delay(33L)
        }
    }

    LaunchedEffect(state.isMrFloatingVideoVisible) {
        owner.videoRigRoot?.enabled = state.isMrFloatingVideoVisible
    }

    DisposableEffect(owner) {
        onDispose {
            owner.saveAllPoses(state)
            runCatching { navigator.restoreWindowContainer(MAIN_WINDOW_CONTAINER_ID) }
            state.isInMrStage = false
            runCatching { PlaneTrackingManager.stop() }
            owner.destroyAll(state)
        }
    }

    val holoStepPanelSize = panelSize(442.dp, Dp.Unspecified)
    val floatingVideoPanelSize = panelSize(492.dp, Dp.Unspecified)
    val ingredientBowlCardSize = panelSize(308.dp, Dp.Unspecified)
    val clockDialCardSize = panelSize(Dp.Unspecified, Dp.Unspecified)
    val controlDockPanelSize = panelSize(508.dp, Dp.Unspecified)
    val palmHudPanelSize = panelSize(268.dp, Dp.Unspecified)
    val gestureFeedbackPanelSize = panelSize(244.dp, Dp.Unspecified)

    val stepGlassStyle = AttachmentPanelStyle(
        backgroundMaterial = Material.Regular,
        cornerRadius = 28.dp,
        highlight = MaterialHighlight.Visible,
    )
    val videoGlassStyle = AttachmentPanelStyle(
        backgroundMaterial = Material.Regular,
        cornerRadius = 26.dp,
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
        cornerRadius = 999.dp,
        highlight = MaterialHighlight.Visible,
    )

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
                        owner.applySpatialDrag(event.targetEntity, event.dragAmount, state)
                    }
                }
                .pointerInput(context, owner) {
                    detectSpatialScaleGesture(
                        context = context,
                        targetedToEntity = TargetEntity.any { owner.isVideoRigEntity(it) },
                    ) { event ->
                        owner.applyVideoScale(event.scaleValue, state)
                    }
                }
                .pointerInput(context, owner) {
                    detectSpatialTapGesture(
                        context = context,
                        targetedToEntity = TargetEntity.any {
                            owner.isIngredientBowlEntity(it) || owner.findClockSlot(it) != null
                        },
                    ) { event ->
                        if (owner.isIngredientBowlEntity(event.targetEntity)) {
                            state.isMrIngredientCardExpanded = !state.isMrIngredientCardExpanded
                        } else {
                            owner.findClockSlot(event.targetEntity)?.let { slot ->
                                state.toggleMrClockExpanded(slot)
                            }
                        }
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
                        onCornerResizeDrag = { dScale ->
                            owner.applyCornerScaleDelta("video", dScale, state)
                        },
                    )
                }

                AttachmentPanel(
                    id = PANEL_ID_INGREDIENT_BOWL,
                    size = ingredientBowlCardSize,
                    alignment = AttachmentPanelComponent.Alignment.CENTER,
                    style = objCardGlassStyle,
                ) {
                    MrIngredientBowlCard(state = state)
                }

                for (slot in 0 until MAX_MR_CLOCK_SLOTS) {
                    AttachmentPanel(
                        id = "mr-clock-card-$slot",
                        size = clockDialCardSize,
                        alignment = AttachmentPanelComponent.Alignment.CENTER,
                        style = clockAutoGlassStyle,
                    ) {
                        val timer = state.activeTimers.getOrNull(slot)
                        MrClockDialCard(
                            slotIndex = slot,
                            timer = timer,
                            isExpanded = slot in state.mrExpandedClockSlots,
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
                        onExitMr = {
                            runCatching { navigator.restoreWindowContainer(MAIN_WINDOW_CONTAINER_ID) }
                            state.isInMrStage = false
                            scope.launch(Dispatchers.Default) { navigator.closeStage() }
                        },
                    )
                }

                AttachmentPanel(
                    id = PANEL_ID_PALM_HUD,
                    size = palmHudPanelSize,
                    alignment = AttachmentPanelComponent.Alignment.CENTER,
                    style = objCardGlassStyle,
                ) {
                    MrPalmMiniHudContent(
                        state = state,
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
                    setName("KitchenWorkspaceRoot")
                    val camAnchor = AnchorComponent(
                        AnchorTarget.createCameraTarget(),
                        AnchorComponent.TrackingMode.ONCE,
                    ).apply {
                        positionOffset = Vector3(0f, -0.02f, -1.05f)
                    }
                    components[AnchorComponent::class.java] = camAnchor
                }
                owner.workspaceAnchorRoot = workspaceRoot
                content.addEntity(workspaceRoot)

                // 1. Clean Step Panel (removed distracting floating heat orb!)
                val stepRig = Entity().apply { setName("HoloStepRig") }
                owner.stepRigRoot = stepRig
                attachments.entity(PANEL_ID_HOLO_STEP)?.let { panel -> stepRig.addChild(panel) }
                stepRig.addChild(
                    createOpticalCrystalGrabBar(
                        barWidthMeters = 0.26f,
                        localOffset = Vector3(0f, -0.26f, 0.016f),
                    ),
                )
                val stepWallHalo = createWallDockLightRail(widthMeters = 0.32f, localOffset = Vector3(0f, 0.25f, -0.012f))
                owner.stepWallHaloBar = stepWallHalo
                stepRig.addChild(stepWallHalo)
                workspaceRoot.addChild(stepRig)

                // 2. Resizable Floating Tutorial Video Panel
                val videoRig = Entity().apply { setName("FloatingVideoRig") }
                owner.videoRigRoot = videoRig
                attachments.entity(PANEL_ID_FLOATING_VIDEO)?.let { panel -> videoRig.addChild(panel) }
                videoRig.addChild(
                    createOpticalCrystalGrabBar(
                        barWidthMeters = 0.28f,
                        localOffset = Vector3(0f, -0.205f, 0.016f),
                    ),
                )
                val videoWallHalo = createWallDockLightRail(widthMeters = 0.36f, localOffset = Vector3(0f, 0.185f, -0.012f))
                owner.videoWallHaloBar = videoWallHalo
                videoRig.addChild(videoWallHalo)
                workspaceRoot.addChild(videoRig)

                // 3. Studio-Sculpted 3D Japanese Ceramic Prep Bowl + Floating Icon Checklist
                val ingRig = owner.ingredientRig
                ingRig.modelPivot.components[TransformComponent::class.java]?.apply {
                    setEulerAngles(EulerAngles(0f, 18f, 0f))
                }
                ingRig.groupRoot.addChild(ingRig.modelPivot)
                val bowlHalo = createCountertopContactHaloRing(outerRadius = 0.088f, yOffset = -0.048f)
                ingRig.contactHaloRing = bowlHalo
                ingRig.groupRoot.addChild(bowlHalo)
                attachEnlargedPinchCollider(ingRig.groupRoot, Vector3(0.18f, 0.14f, 0.18f))
                attachments.entity(PANEL_ID_INGREDIENT_BOWL)?.let { cardEntity ->
                    cardEntity.components[TransformComponent::class.java]
                        ?.setPosition(Vector3(0f, 0.165f, 0f))
                    ingRig.cardEntity = cardEntity
                    ingRig.groupRoot.addChild(cardEntity)
                }
                ingRig.groupRoot.enabled = state.isMrIngredientBowlVisible
                workspaceRoot.addChild(ingRig.groupRoot)

                // 4. Studio-Sculpted 3D Minimalist Aluminum Kitchen Timer Clocks
                owner.clockRigs.forEachIndexed { slot, clockRig ->
                    clockRig.modelPivot.components[TransformComponent::class.java]?.apply {
                        setEulerAngles(EulerAngles(0f, 84f, 0f))
                    }
                    clockRig.groupRoot.addChild(clockRig.modelPivot)
                    val contactRing = createCountertopContactHaloRing(outerRadius = 0.076f, yOffset = -0.068f)
                    clockRig.contactHaloRing = contactRing
                    clockRig.groupRoot.addChild(contactRing)
                    attachEnlargedPinchCollider(clockRig.groupRoot, Vector3(0.16f, 0.18f, 0.14f))
                    attachments.entity("mr-clock-card-$slot")?.let { cardEntity ->
                        cardEntity.components[TransformComponent::class.java]
                            ?.setPosition(Vector3(0f, 0.145f, 0f))
                        clockRig.groupRoot.addChild(cardEntity)
                    }
                    clockRig.groupRoot.enabled = (slot == 0)
                    workspaceRoot.addChild(clockRig.groupRoot)
                }

                // 5. Sleek Icon-First MR Control Dock
                val dockRig = Entity().apply { setName("ControlDockRig") }
                owner.dockRigRoot = dockRig
                attachments.entity(PANEL_ID_CONTROL_DOCK)?.let { panel -> dockRig.addChild(panel) }
                dockRig.addChild(
                    createOpticalCrystalGrabBar(
                        barWidthMeters = 0.24f,
                        localOffset = Vector3(0f, -0.072f, 0.016f),
                    ),
                )
                workspaceRoot.addChild(dockRig)

                // 6. Left-Hand Palm Mini HUD (Stage-space entity updated directly at 40Hz)
                val handRoot = Entity().apply { setName("HandTrackingStageRoot") }
                owner.handTrackingRoot = handRoot
                content.addEntity(handRoot)

                val palmHudRig = Entity().apply {
                    setName("PalmMiniHudRig")
                    enabled = false
                }
                owner.palmHudRigRoot = palmHudRig
                attachments.entity(PANEL_ID_PALM_HUD)?.let { panel -> palmHudRig.addChild(panel) }
                handRoot.addChild(palmHudRig)

                // 7. Camera-Attached Gesture Priming & Confirmation Capsule (hidden when idle)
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
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MrHoloStepPanelContent(
    state: CookingStateHolder,
    onCornerResizeDrag: (Float) -> Unit,
) {
    val recipe = state.activeGuideRecipe
    val step = state.activeGuideStep
    val shape = RoundedCornerShape(28.dp)
    if (recipe == null || step == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .mrGlassSpecularOverlay(cornerRadius = 28.dp)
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
            Text("请先在主页选菜", style = PicoTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        return
    }
    val stepIndex = state.activeGuideStepIndex
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val animatedAccent by animateColorAsState(
        targetValue = dishPalette.accent,
        animationSpec = tween(550),
        label = "MrDishAccent",
    )
    val animatedTextAccent by animateColorAsState(
        targetValue = dishPalette.adaptiveTextColor(),
        animationSpec = tween(550),
        label = "MrDishTextAccent",
    )
    var mrTimerSec by remember(recipe.id, stepIndex) { mutableIntStateOf(step.durationSeconds.coerceIn(10, 1800)) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .mrGlassSpecularOverlay(cornerRadius = 28.dp, accentRim = animatedAccent)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            // Compact Icon-First Header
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
                        painter = KitchenIcons.ChefPot,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = animatedTextAccent,
                    )
                    Text(
                        text = "${recipe.title} · ${stepIndex + 1}/${recipe.steps.size}",
                        style = PicoTheme.typography.labelLarge,
                        color = animatedTextAccent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.mrStepWallDocked) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(KitchenColors.adaptiveSage(), CircleShape),
                        )
                    }
                    Icon(
                        painter = KitchenIcons.Flame,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = KitchenColors.adaptiveAmber(),
                    )
                    Text(
                        text = step.heatLevel,
                        style = PicoTheme.typography.labelMedium,
                        color = KitchenColors.adaptiveAmber(),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (state.selectedRecipes.size > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.selectedRecipes.forEach { dish ->
                        ToggleableChip(
                            label = { Text(dish.title) },
                            isToggleOn = dish.id == recipe.id,
                            onClick = { state.switchActiveGuideRecipe(dish.id) },
                        )
                    }
                }
            }

            Text(
                text = step.title,
                style = PicoTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = step.instruction,
                style = PicoTheme.typography.bodyMediumMultiline,
            )

            // Sleek icon + slider quick clock setter
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            modifier = Modifier.size(18.dp),
                            tint = animatedTextAccent,
                        )
                        Text(
                            text = TimeFormat.formatClock(mrTimerSec),
                            style = PicoTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = animatedTextAccent,
                        )
                    }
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
                                modifier = Modifier.size(14.dp),
                            )
                        },
                    ) {
                        Text("开计", fontWeight = FontWeight.SemiBold)
                    }
                }
                Slider(
                    value = mrTimerSec.coerceAtMost(1800).toFloat(),
                    onValueChange = { raw ->
                        mrTimerSec = ((raw / 10f).roundToInt() * 10).coerceIn(10, 1800)
                    },
                    valueRange = 10f..1800f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Crisp enlarged icon-led step navigation for busy-hand pinching
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    modifier = Modifier
                        .weight(1f)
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
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) { Text("上步", fontWeight = FontWeight.Medium) }

                Button(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    onClick = { state.moveGuideStep(+1) },
                    enabled = stepIndex < recipe.steps.lastIndex,
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = animatedAccent,
                        contentColor = KitchenColors.InkDark,
                    ),
                    trailingIcon = {
                        Icon(
                            painter = KitchenIcons.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) { Text("下步", fontWeight = FontWeight.Bold) }
            }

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
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(q)
                            }
                        },
                        onClick = { state.askCopilotQuestion(q) },
                    )
                }
            }

            val latestQa = state.copilotHistory.firstOrNull()
            val adaptiveIce = KitchenColors.adaptiveIce()
            if (state.copilotStreamingDraft.isNotBlank()) {
                Text(
                    text = state.copilotStreamingDraft,
                    style = PicoTheme.typography.bodySmall,
                    color = adaptiveIce,
                    fontWeight = FontWeight.Medium,
                )
            } else if (latestQa != null && latestQa.recipeTitle == recipe.title) {
                Text(
                    text = latestQa.answer,
                    style = PicoTheme.typography.bodySmall,
                    color = adaptiveIce,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        PicoCornerResizeHandleOverlay(
            modifier = Modifier.align(Alignment.BottomEnd).zOffset { 28f },
            cornerRadius = 28.dp,
            accentColor = animatedAccent,
            currentScale = state.mrStepScale,
            minScale = 0.70f,
            maxScale = 1.85f,
            onResizeDeltaScale = onCornerResizeDrag,
        )
    }
}

/**
 * Floating icon-coded ingredient checklist perched right above the tangible 3D Ceramic Ingredient Bowl.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MrIngredientBowlCard(state: CookingStateHolder) {
    val recipe = state.activeGuideRecipe
    val shape = RoundedCornerShape(24.dp)
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val dishTextColor = dishPalette.adaptiveTextColor()
    val sageColor = KitchenColors.adaptiveSage()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .mrGlassSpecularOverlay(cornerRadius = 24.dp, accentRim = dishPalette.accent)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    painter = KitchenIcons.IngredientBowl,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = dishTextColor,
                )
                Text(
                    text = recipe?.let { "${it.title} · 用料" } ?: "备菜碗",
                    style = PicoTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = dishTextColor,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (recipe != null) {
                    val doneCount = recipe.ingredients.count { it.uniqueKey(recipe.id) in state.checkedPrepKeys }
                    Text(
                        text = "$doneCount/${recipe.ingredients.size}",
                        style = PicoTheme.typography.labelMedium,
                        color = sageColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(
                    onClick = { state.isMrIngredientCardExpanded = false },
                    size = IconButtonDefaults.Small,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = KitchenColors.GlassControlSubtle,
                        contentColor = PicoTheme.colorScheme.labelSecondary,
                    ),
                ) {
                    Icon(
                        painter = KitchenIcons.CloseCross,
                        contentDescription = "收起用料清单",
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        if (recipe == null || recipe.ingredients.isEmpty()) {
            Text(
                text = "选菜后显示食材",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                recipe.ingredients.forEach { ing ->
                    val key = ing.uniqueKey(recipe.id)
                    val checked = key in state.checkedPrepKeys
                    val catIcon = when (ing.category) {
                        "调料" -> KitchenIcons.SeasoningBottle
                        "配料" -> KitchenIcons.LeafVeggie
                        else -> KitchenIcons.IngredientBowl
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (checked) KitchenColors.SageGlow else KitchenColors.GlassControlFill,
                            )
                            .clickable { state.togglePrepItem(key) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = if (checked) KitchenIcons.CheckMark else catIcon,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (checked) sageColor else dishTextColor,
                        )
                        Text(
                            text = "${ing.name} ${ing.amount}",
                            style = PicoTheme.typography.bodyTiny,
                            color = PicoTheme.colorScheme.labelPrimary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MrFloatingVideoPanelContent(
    state: CookingStateHolder,
    onCornerResizeDrag: (Float) -> Unit,
) {
    val recipe = state.activeGuideRecipe ?: return
    val step = state.activeGuideStep ?: return
    val context = LocalContext.current
    val shape = RoundedCornerShape(26.dp)
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val animatedAccent by animateColorAsState(
        targetValue = dishPalette.accent,
        animationSpec = tween(550),
        label = "MrVideoAccent",
    )
    val animatedTextAccent by animateColorAsState(
        targetValue = dishPalette.adaptiveTextColor(),
        animationSpec = tween(550),
        label = "MrVideoTextAccent",
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .mrGlassSpecularOverlay(cornerRadius = 26.dp, accentRim = animatedAccent)
                .pointerInput(context, state) {
                    detectSpatialScaleGesture(context) { event ->
                        val delta = event.scaleValue
                        if (delta.isFinite() && delta > 0f) {
                            state.mrVideoScale = (state.mrVideoScale * delta).coerceIn(0.65f, 2.35f)
                        }
                    }
                }
                .padding(14.dp),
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
                        tint = animatedTextAccent,
                    )
                    Text(
                        text = recipe.title,
                        style = PicoTheme.typography.labelLarge,
                        color = PicoTheme.colorScheme.labelPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (state.mrVideoWallDocked) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(KitchenColors.adaptiveSage(), CircleShape),
                        )
                    }
                }

                Icon(
                    painter = if (state.isStepAbLoopEnabled) KitchenIcons.LoopArrows else KitchenIcons.PlayTriangle,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = animatedTextAccent,
                )
            }

            Box(modifier = Modifier.fillMaxWidth().zOffset { 22f }) {
                StepVisualCard(
                    recipe = recipe,
                    step = step,
                    state = state,
                    videoHeight = 248.dp,
                    compactControls = true,
                    isPlaybackActive = state.isInMrStage && state.isMrFloatingVideoVisible,
                )
            }
        }

        PicoCornerResizeHandleOverlay(
            modifier = Modifier.align(Alignment.BottomEnd).zOffset { 28f },
            cornerRadius = 26.dp,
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
        else -> accentColor.copy(alpha = 0.42f)
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.BottomEnd,
    ) {
        if (isActivelyResizing && (atMin || atMax)) {
            Box(
                modifier = Modifier
                    .padding(end = 56.dp, bottom = 14.dp)
                    .background(Color(0xC8101622), RoundedCornerShape(999.dp))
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
                .size(64.dp)
                .spatialHoverEffect { ctx ->
                    animation(spring(dampingRatio = 0.82f, stiffness = 1200f, delayMillis = 0)) {
                        alpha(if (ctx.isActive || isActivelyResizing) 1.0f else 0.16f)
                        scale(if (ctx.isActive || isActivelyResizing) 1.14f else 0.94f, origin = TransformOrigin(1f, 1f))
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
                    val inset = 7.dp.toPx()
                    val arcRadius = (cornerRadius.toPx() - 4.dp.toPx()).coerceIn(14f, size.minDimension * 0.48f)
                    val arcDiameter = arcRadius * 2f
                    val arcTopLeft = Offset(size.width - inset - arcDiameter, size.height - inset - arcDiameter)

                    drawArc(
                        color = haloColor.copy(alpha = if (isActivelyResizing) 0.78f else 0.40f),
                        startAngle = 4f,
                        sweepAngle = 82f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = Size(arcDiameter, arcDiameter),
                        style = Stroke(width = (if (isActivelyResizing) 11.dp else 7.dp).toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = Color.White.copy(alpha = if (isActivelyResizing) 1.0f else 0.96f),
                        startAngle = 8f,
                        sweepAngle = 74f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = Size(arcDiameter, arcDiameter),
                        style = Stroke(width = (if (isActivelyResizing) 4.2.dp else 3.4.dp).toPx(), cap = StrokeCap.Round),
                    )
                },
        )
    }
}

/**
 * Objects-first floating dial UI perched above each 3D Minimalist Aluminum Kitchen Timer Clock:
 * - Collapsed by default into a compact, unobtrusive capsule (`定时` or live `MM:SS` countdown + play/pause)
 *   so the sculpted 3D clock stays the visual star on the stove countertop.
 * - Expands into full slider & adjustment controls on tap (or automatically while ringing / overtime).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MrClockDialCard(
    slotIndex: Int,
    timer: KitchenTimerItem?,
    isExpanded: Boolean,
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
        val pillShape = RoundedCornerShape(999.dp)
        Row(
            modifier = Modifier
                .width(if (timer == null) 142.dp else 188.dp)
                .clip(pillShape)
                .backgroundMaterial(
                    enable = true,
                    style = Material.Regular,
                    highlight = MaterialHighlight.Visible,
                )
                .mrGlassSpecularOverlay(cornerRadius = 999.dp, accentRim = pillAccent)
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 14.dp, vertical = 9.dp),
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
                    tint = pillTextColor,
                )
                Text(
                    text = if (timer == null) "定时" else TimeFormat.formatClock(timer.remainingSeconds),
                    style = PicoTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = pillTextColor,
                )
            }

            if (timer != null) {
                IconButton(
                    onClick = { state.togglePauseTimer(timer.id) },
                    size = IconButtonDefaults.Small,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) {
                    Icon(
                        painter = if (timer.status == TimerRiskStatus.PAUSED) {
                            KitchenIcons.PlayTriangle
                        } else {
                            KitchenIcons.PauseBars
                        },
                        contentDescription = if (timer.status == TimerRiskStatus.PAUSED) "继续" else "暂停",
                        modifier = Modifier.size(13.dp),
                    )
                }
            } else {
                Icon(
                    painter = KitchenIcons.PlusMark,
                    contentDescription = "展开定时",
                    modifier = Modifier.size(14.dp),
                    tint = PicoTheme.colorScheme.labelSecondary,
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
                        painter = KitchenIcons.AlarmClock,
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
                            state.startNamedTimer("计时器", draftSec)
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
                            painter = KitchenIcons.CloseCross,
                            contentDescription = "收起",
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
        timer.isRinging || timer.status == TimerRiskStatus.OVERTIME -> KitchenColors.RoseAlert
        timer.isWarningSoon -> KitchenColors.adaptiveAmber()
        else -> KitchenColors.adaptiveSage()
    }

    Column(
        modifier = Modifier
            .width(292.dp)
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
                    painter = KitchenIcons.AlarmClock,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = accent,
                )
                Text(
                    text = timer.label,
                    style = PicoTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SymbolicCircularProgressIndicator(
                    progress = { timer.progressFraction },
                    progressSymbol = {
                        Text("${(timer.progressFraction * 100).toInt()}%", style = PicoTheme.typography.bodyTiny)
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
                            painter = KitchenIcons.CloseCross,
                            contentDescription = "收起",
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = TimeFormat.formatClock(timer.remainingSeconds),
            style = PicoTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = accent,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            listOf(-60 to "-1m", -15 to "-15s", +15 to "+15s", +60 to "+1m").forEach { (delta, lbl) ->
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
                    Text("关闹钟", fontWeight = FontWeight.SemiBold)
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
                    painter = KitchenIcons.CloseCross,
                    contentDescription = "关闭",
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/**
 * Ultra-clean Icon-First MR Control Dock (replaces text-heavy dock bar with pure spatial icons).
 */
@Composable
private fun MrControlDockContent(
    state: CookingStateHolder,
    onRequestGesturePermission: () -> Unit,
    onExitMr: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    val dishPalette = DishThemeExtractor.paletteFor(state.activeGuideRecipe)
    val dishTextColor = dishPalette.adaptiveTextColor()
    val audioEffectPlayer = LocalAudioEffectPlayer.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .mrGlassSpecularOverlay(cornerRadius = 999.dp, accentRim = dishPalette.accent)
            .padding(horizontal = 14.dp, vertical = 10.dp),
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
            icon = KitchenIcons.IngredientBowl,
            label = "备料",
            active = state.isMrIngredientBowlVisible,
            activeTint = KitchenColors.adaptiveSage(),
            onClick = { state.isMrIngredientBowlVisible = !state.isMrIngredientBowlVisible },
        )

        DockIconToggle(
            icon = KitchenIcons.ResetCenter,
            label = "重置",
            active = false,
            activeTint = dishTextColor,
            onClick = { state.mrResetLayoutToken++ },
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
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) KitchenColors.GlassControlFill else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            painter = icon,
            contentDescription = label,
            modifier = Modifier.size(19.dp),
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
 * Compact wet-hand mini watch-HUD projected above the user's open left palm.
 */
@Composable
private fun MrPalmMiniHudContent(
    state: CookingStateHolder,
    onActionToast: (String) -> Unit,
) {
    val recipe = state.activeGuideRecipe
    val step = state.activeGuideStep
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val dishTextColor = dishPalette.adaptiveTextColor()
    val audioEffectPlayer = LocalAudioEffectPlayer.current
    val shape = RoundedCornerShape(24.dp)

    if (recipe == null || step == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .mrGlassSpecularOverlay(cornerRadius = 24.dp)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = KitchenIcons.ChefPot,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = KitchenColors.adaptiveChampagne(),
            )
            Text("请先选择菜谱", style = PicoTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        return
    }

    val stepIndex = state.activeGuideStepIndex
    val ringingTimer = state.activeTimers.firstOrNull { it.isRinging }
    val topTimer = ringingTimer ?: state.activeTimers.firstOrNull()
    val timerColor = when {
        ringingTimer != null -> KitchenColors.RoseAlert
        topTimer?.isWarningSoon == true -> KitchenColors.adaptiveAmber()
        else -> KitchenColors.adaptiveSage()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .mrGlassSpecularOverlay(cornerRadius = 24.dp, accentRim = dishPalette.accent)
            .padding(12.dp),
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
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(dishPalette.accent, CircleShape),
                )
                Text(
                    text = "${stepIndex + 1}/${recipe.steps.size}",
                    style = PicoTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = dishTextColor,
                )
                Icon(
                    painter = KitchenIcons.Flame,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = KitchenColors.adaptiveAmber(),
                )
                Text(
                    text = step.heatLevel,
                    style = PicoTheme.typography.bodyTiny,
                    color = KitchenColors.adaptiveAmber(),
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (topTimer != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = KitchenIcons.AlarmClock,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = timerColor,
                    )
                    Text(
                        text = TimeFormat.formatClock(topTimer.remainingSeconds),
                        style = PicoTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = timerColor,
                    )
                }
            }
        }

        Text(
            text = step.title,
            style = PicoTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                modifier = Modifier
                    .weight(0.85f)
                    .height(40.dp),
                enabled = stepIndex > 0,
                onClick = {
                    state.moveGuideStep(-1)
                    runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                    onActionToast("掌心表盘 · 第 ${state.activeGuideStepIndex + 1} 步")
                },
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.GlassControlFill,
                    contentColor = PicoTheme.colorScheme.labelPrimary,
                ),
                leadingIcon = {
                    Icon(
                        painter = KitchenIcons.ChevronLeft,
                        contentDescription = "上步",
                        modifier = Modifier.size(14.dp),
                    )
                },
            ) {
                Text("上")
            }

            Button(
                modifier = Modifier
                    .weight(1.05f)
                    .height(40.dp),
                enabled = stepIndex < recipe.steps.lastIndex,
                onClick = {
                    state.moveGuideStep(+1)
                    runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateSuccess) }
                    onActionToast("掌心表盘 · 第 ${state.activeGuideStepIndex + 1} 步")
                },
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = dishPalette.accent,
                    contentColor = KitchenColors.InkDark,
                ),
                trailingIcon = {
                    Icon(
                        painter = KitchenIcons.ChevronRight,
                        contentDescription = "下步",
                        modifier = Modifier.size(14.dp),
                    )
                },
            ) {
                Text("下步", fontWeight = FontWeight.Bold)
            }

            IconButton(
                onClick = {
                    state.requestToggleVideoPlayPause()
                    runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                    onActionToast(if (state.isVideoCurrentlyPlaying) "已暂停视频" else "已播放视频")
                },
                size = IconButtonDefaults.Small,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = KitchenColors.GlassControlFill,
                    contentColor = PicoTheme.colorScheme.labelPrimary,
                ),
            ) {
                Icon(
                    painter = if (state.isVideoCurrentlyPlaying) KitchenIcons.PauseBars else KitchenIcons.PlayTriangle,
                    contentDescription = "播停视频",
                    modifier = Modifier.size(14.dp),
                )
            }

            if (ringingTimer != null) {
                Button(
                    modifier = Modifier
                        .weight(1.05f)
                        .height(40.dp),
                    onClick = {
                        state.silenceAnyRingingAlarm(ringingTimer.id)
                        runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateSuccess) }
                        onActionToast("闹钟已停响")
                    },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.PearlPrimary,
                        contentColor = KitchenColors.InkDark,
                    ),
                ) {
                    Text("停响", fontWeight = FontWeight.Bold)
                }
            } else if (topTimer != null) {
                Button(
                    modifier = Modifier
                        .weight(1.05f)
                        .height(40.dp),
                    onClick = {
                        state.adjustTimerSeconds(topTimer.id, 30)
                        runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.OpClick) }
                        onActionToast("计时 +30s")
                    },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) {
                    Text("+30s", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    modifier = Modifier
                        .weight(1.05f)
                        .height(40.dp),
                    onClick = {
                        state.startCurrentStepTimer()
                        runCatching { audioEffectPlayer.playSystem(SpatialSoundEffect.StateSuccess) }
                        onActionToast("已开始本步计时")
                    },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) {
                    Text("开计", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Lightweight camera-attached gesture priming & confirmation pill; completely invisible when idle.
 */
@Composable
private fun MrGestureFeedbackCapsule(
    priming: GesturePrimingState,
    confirmBanner: Pair<String, Boolean>?,
    state: CookingStateHolder,
) {
    if (confirmBanner == null && priming.kind == GesturePrimingKind.NONE) {
        Box(modifier = Modifier.size(1.dp))
        return
    }

    val dishPalette = DishThemeExtractor.paletteFor(state.activeGuideRecipe)
    val pillShape = RoundedCornerShape(999.dp)
    val accent = when {
        confirmBanner != null -> if (confirmBanner.second) KitchenColors.adaptiveSage() else dishPalette.accent
        priming.kind == GesturePrimingKind.THUMBS_UP_NEXT -> KitchenColors.adaptiveSage()
        else -> dishPalette.accent
    }
    val iconPainter = when {
        confirmBanner != null -> KitchenIcons.CheckMark
        priming.kind == GesturePrimingKind.THUMBS_UP_NEXT -> KitchenIcons.ThumbsUp
        else -> KitchenIcons.HandGesture
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(pillShape)
            .backgroundMaterial(
                enable = true,
                style = Material.Regular,
                highlight = MaterialHighlight.Visible,
            )
            .mrGlassSpecularOverlay(cornerRadius = 999.dp, accentRim = accent)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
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
                text = confirmBanner?.first ?: priming.label,
                style = PicoTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = PicoTheme.colorScheme.labelPrimary,
                maxLines = 1,
            )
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

/**
 * Loads the studio-sculpted `mr_clock_timer.glb` (Tripo-V3.1, 22.6k tris, full PBR anodized aluminum + recessed dial)
 * scaled to a realistic 13.5cm countertop kitchen timer.
 */
private suspend fun loadClockTimerGlb(rig: ClockBeaconRig) {
    if (rig.loadedModelEntity != null) return
    val model = runCatching {
        Entity.loadSuspend(ASSET_CLOCK_GLB).also { loaded ->
            loaded.components[TransformComponent::class.java]?.apply {
                scaleVector = Vector3(0.135f, 0.135f, 0.135f)
            }
            loaded.createCollisionShapes(true)
            loaded.enableLoadedHierarchyHits()
        }
    }.getOrNull() ?: return

    rig.modelPivot.addChild(model)
    rig.loadedModelEntity = model
}

/**
 * Updates a subtle grounded optical status ring beneath the designer clock ONLY while running/warning/ringing.
 */
private fun updateClockStatusRing(rig: ClockBeaconRig, mode: ClockVisualMode) {
    rig.statusRingEntity?.destroy(true)
    rig.statusRingEntity = null
    rig.loadedMode = mode
    if (!mode.showRing) return

    val ringMat = PhysicallyBasedMaterial.create(BlendingMode.TRANSPARENT).apply {
        setBaseColor(Color4.fromLinearHex(mode.ringHex))
        setOpacity(0.55f)
        setRoughness(0.06f)
        setEmissiveColor(Color4.fromLinearHex(mode.emissiveHex))
    }
    val ring = ModelEntity(MeshResource.createTorus(0.070f, 0.0028f), ringMat).apply {
        setName("ClockStatusRing_${rig.slotIndex}")
        components[TransformComponent::class.java]?.apply {
            setPosition(Vector3(0f, -0.066f, 0f))
            setEulerAngles(EulerAngles(90f, 0f, 0f))
        }
    }
    rig.groupRoot.addChild(ring)
    rig.statusRingEntity = ring
}

/**
 * Loads the studio-sculpted `mr_ingredient_bowl.glb` (Tripo-V3.1, 24.5k tris, Japanese stoneware + oak base + fresh ingredients)
 * scaled to a realistic 16.5cm countertop ceramic prep bowl.
 */
private suspend fun loadIngredientBowlGlb(rig: IngredientBowlRig) {
    if (rig.loadedModelEntity != null) return
    val model = runCatching {
        Entity.loadSuspend(ASSET_BOWL_GLB).also { loaded ->
            loaded.components[TransformComponent::class.java]?.apply {
                scaleVector = Vector3(0.165f, 0.165f, 0.165f)
            }
            loaded.createCollisionShapes(true)
            loaded.enableLoadedHierarchyHits()
        }
    }.getOrNull() ?: return

    rig.modelPivot.addChild(model)
    rig.loadedModelEntity = model
}

private fun Entity.enableLoadedHierarchyHits() {
    if (components.has(CollisionComponent::class.java)) {
        components.set(InteractableComponent())
        components.set(HoverEffectComponent())
    }
    getChildren().forEach { child -> child.enableLoadedHierarchyHits() }
}

private fun createOpticalCrystalGrabBar(
    barWidthMeters: Float,
    localOffset: Vector3,
): Entity {
    val visualMesh = MeshResource.createBox(Vector3(barWidthMeters, 0.013f, 0.015f), 0.0065f)
    val mat = PhysicallyBasedMaterial.create(BlendingMode.TRANSPARENT).apply {
        setBaseColor(Color4.fromLinearHex("EDF7FFFF"))
        setOpacity(0.32f)
        setRoughness(0.04f)
        setMetallic(0.14f)
        setEmissiveColor(Color4.fromLinearHex("223A4AFF"))
    }
    val barEntity = ModelEntity(visualMesh, mat).apply {
        setName("OpticalCrystalGrabHandle")
        components[TransformComponent::class.java]?.setPosition(localOffset)
    }
    attachEnlargedPinchCollider(barEntity, Vector3(barWidthMeters + 0.08f, 0.075f, 0.085f))
    return barEntity
}

private fun createWallDockLightRail(
    widthMeters: Float,
    localOffset: Vector3,
): Entity {
    val mesh = MeshResource.createBox(Vector3(widthMeters, 0.005f, 0.006f), 0.0025f)
    val mat = PhysicallyBasedMaterial.create(BlendingMode.TRANSPARENT).apply {
        setBaseColor(Color4.fromLinearHex("74E4B0FF"))
        setOpacity(0.58f)
        setRoughness(0.06f)
        setEmissiveColor(Color4.fromLinearHex("5CE2A4FF"))
    }
    return ModelEntity(mesh, mat).apply {
        setName("WallDockOpticalRail")
        components[TransformComponent::class.java]?.setPosition(localOffset)
        enabled = false
    }
}

private fun createCountertopContactHaloRing(
    outerRadius: Float = 0.084f,
    yOffset: Float = -0.055f,
): Entity {
    val torus = MeshResource.createTorus(outerRingRadius = outerRadius, innerRingRadius = 0.0038f)
    val mat = PhysicallyBasedMaterial.create(BlendingMode.TRANSPARENT).apply {
        setBaseColor(Color4.fromLinearHex("74E4B0FF"))
        setOpacity(0.52f)
        setRoughness(0.05f)
        setEmissiveColor(Color4.fromLinearHex("48D89AFF"))
    }
    return ModelEntity(torus, mat).apply {
        setName("CountertopContactHaloRing")
        components[TransformComponent::class.java]?.apply {
            setPosition(Vector3(0f, yOffset, 0f))
            setEulerAngles(EulerAngles(90f, 0f, 0f))
        }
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

private fun computePlaneNormal(orientation: PlaneOrientation, q: Quat): Vector3 {
    if (orientation == PlaneOrientation.HORIZONTAL_UPWARD) {
        return Vector3(0f, 1f, 0f)
    }
    val localAxis = if (orientation == PlaneOrientation.VERTICAL) Vector3(0f, 0f, 1f) else Vector3(0f, 1f, 0f)
    val ux = q.x
    val uy = q.y
    val uz = q.z
    val s = q.w
    val dotUV = ux * localAxis.x + uy * localAxis.y + uz * localAxis.z
    val dotUU = ux * ux + uy * uy + uz * uz
    val cx = uy * localAxis.z - uz * localAxis.y
    val cy = uz * localAxis.x - ux * localAxis.z
    val cz = ux * localAxis.y - uy * localAxis.x
    return Vector3(
        2f * dotUV * ux + (s * s - dotUU) * localAxis.x + 2f * s * cx,
        2f * dotUV * uy + (s * s - dotUU) * localAxis.y + 2f * s * cy,
        2f * dotUV * uz + (s * s - dotUU) * localAxis.z + 2f * s * cz,
    )
}
