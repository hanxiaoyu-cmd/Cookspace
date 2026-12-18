package com.pico.cookassistant.mr

import com.pico.cookassistant.voice.VoiceCommand
import com.pico.cookassistant.voice.VoiceCommandParser
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceAndPlaneSnapTest {

    @Test
    fun voiceCommandParser_recognizesAllSevenHandsFreeKitchenCommands() {
        assertEquals(VoiceCommand.NEXT_STEP, VoiceCommandParser.parse("请帮我翻到下一步"))
        assertEquals(VoiceCommand.PREV_STEP, VoiceCommandParser.parse("退回上一步看看"))
        assertEquals(VoiceCommand.START_TIMER, VoiceCommandParser.parse("现在开始计时"))
        assertEquals(VoiceCommand.ADD_ONE_MINUTE, VoiceCommandParser.parse("还没熟，再加一分钟"))
        assertEquals(VoiceCommand.PAUSE_VIDEO, VoiceCommandParser.parse("暂停视频"))
        assertEquals(VoiceCommand.REPLAY_STEP, VoiceCommandParser.parse("重播这一步刀工"))
        assertEquals(VoiceCommand.DISMISS_ALARM, VoiceCommandParser.parse("我知道了，关闭闹钟"))
        assertNull(VoiceCommandParser.parse("今天天气真不错"))
    }

    @Test
    fun snapPanelToVerticalWall_alignsAndRepositionsAcrossPerpendicularWalls() {
        val frontWall = DetectedKitchenPlane(
            uuidString = "wall-front-01",
            centerX = 0f,
            centerY = 1.4f,
            centerZ = -1.20f,
            normalX = 0f,
            normalY = 0f,
            normalZ = 1f,
            extentWidth = 2.4f,
            extentDepth = 2.0f,
            semanticLabel = "WALL",
            verticalExtent = 2.0f,
        )
        val sideWall = DetectedKitchenPlane(
            uuidString = "wall-left-02",
            centerX = -1.40f,
            centerY = 1.4f,
            centerZ = 0f,
            normalX = 1f,
            normalY = 0f,
            normalZ = 0f,
            extentWidth = 3.2f,
            extentDepth = 2.4f,
            semanticLabel = "WALL",
            verticalExtent = 2.4f,
        )

        val snappedFront = PlaneSnapEngine.snapPanelToVerticalWall(
            rawX = 0.1f,
            rawY = 1.42f,
            rawZ = -1.08f,
            defaultYawDegrees = 15f,
            planes = listOf(frontWall, sideWall),
            viewerX = 0f,
            viewerZ = 0f,
        )
        assertEquals("wall-front-01", snappedFront.snappedToPlaneUuid)
        assertEquals(-1.20f + PlaneSnapEngine.WALL_STANDOFF_METERS, snappedFront.z, 0.001f)
        assertEquals(0f, snappedFront.yawDegrees, 0.5f)

        // Drag panel over near the left perpendicular wall -> snaps cleanly to +X normal (yaw = 90°)
        val snappedSide = PlaneSnapEngine.snapPanelToVerticalWall(
            rawX = -1.22f,
            rawY = 1.45f,
            rawZ = 0.10f,
            defaultYawDegrees = 0f,
            planes = listOf(frontWall, sideWall),
            viewerX = 0f,
            viewerZ = 0f,
        )
        assertEquals("wall-left-02", snappedSide.snappedToPlaneUuid)
        assertEquals(-1.40f + PlaneSnapEngine.WALL_STANDOFF_METERS, snappedSide.x, 0.001f)
        assertEquals(90f, snappedSide.yawDegrees, 0.5f)
    }

    @Test
    fun snapBeaconToHorizontalCountertop_snapsOntoStoveTableAndIgnoresFloor() {
        val floor = DetectedKitchenPlane(
            uuidString = "floor-01",
            centerX = 0f,
            centerY = 0.0f,
            centerZ = -0.9f,
            normalX = 0f,
            normalY = 1f,
            normalZ = 0f,
            extentWidth = 3f,
            extentDepth = 3f,
            semanticLabel = "FLOOR",
        )
        val stoveCounter = DetectedKitchenPlane(
            uuidString = "table-stove-01",
            centerX = 0.3f,
            centerY = 0.85f,
            centerZ = -0.9f,
            normalX = 0f,
            normalY = 1f,
            normalZ = 0f,
            extentWidth = 1.2f,
            extentDepth = 0.8f,
            semanticLabel = "TABLE",
        )

        val snapped = PlaneSnapEngine.snapBeaconToHorizontalCountertop(
            rawX = 0.35f,
            rawY = 0.98f,
            rawZ = -0.88f,
            planes = listOf(floor, stoveCounter),
        )

        assertNotNull(snapped.snappedToPlaneUuid)
        assertEquals("table-stove-01", snapped.snappedToPlaneUuid)
        assertEquals(0.85f + PlaneSnapEngine.COUNTERTOP_BEACON_OFFSET_Y, snapped.y, 0.001f)
    }

    @Test
    fun computeKitchenWallMountLayout_selectsLargestNearbyVerticalWallFlushAndPlumb() {
        val smallFrontPartition = DetectedKitchenPlane(
            uuidString = "wall-front-small",
            centerX = 0f,
            centerY = 1.35f,
            centerZ = -1.10f,
            normalX = 0f,
            normalY = 0f,
            normalZ = 1f,
            extentWidth = 0.80f,
            extentDepth = 0.70f,
            semanticLabel = "CABINET",
            verticalExtent = 0.70f,
            isSystemVertical = true,
        )
        val largeSideWall = DetectedKitchenPlane(
            uuidString = "wall-left-big",
            centerX = -1.40f,
            centerY = 1.45f,
            centerZ = 0.0f,
            normalX = 1f,
            normalY = 0f,
            normalZ = 0f,
            extentWidth = 3.20f,
            extentDepth = 2.50f,
            semanticLabel = "WALL",
            verticalExtent = 2.50f,
            isSystemVertical = true,
        )

        val viewerPos = Vec3(0f, 1.40f, 0f)
        val layout = PlaneSnapEngine.computeKitchenWallMountLayout(
            viewerPos = viewerPos,
            viewerForward = Vec3(0f, 0f, -1f),
            planes = listOf(smallFrontPartition, largeSideWall),
            maxClockSlots = 4,
        )

        assertNotNull(layout)
        assertEquals("wall-left-big", layout!!.wallUuid)
        assertEquals(0f, layout.stepPose.pitchDegrees, 0.001f)
        assertEquals(0f, layout.videoPose.pitchDegrees, 0.001f)
        assertEquals(0f, layout.dockPose.pitchDegrees, 0.001f)
        assertEquals(90f, layout.stepPose.yawDegrees, 0.5f)
        assertEquals(90f, layout.videoPose.yawDegrees, 0.5f)
        assertEquals(90f, layout.dockPose.yawDegrees, 0.5f)
        // Strictly coplanar against x = -1.40f wall with identical standoff & aligned height
        val expectedX = -1.40f + PlaneSnapEngine.WALL_STANDOFF_METERS
        assertEquals(expectedX, layout.stepPose.position.x, 0.001f)
        assertEquals(expectedX, layout.videoPose.position.x, 0.001f)
        assertEquals(expectedX, layout.dockPose.position.x, 0.001f)
        assertEquals(layout.stepPose.position.y, layout.videoPose.position.y, 0.001f)
    }

    @Test
    fun extractPlaneFromAnchorData_handlesBothXyAndXzLocalPlaneConventionsAccurately() {
        // 1. OpenXR-style XY local plane (z = 0) rotated 45 deg around Y
        val thetaRad = Math.toRadians(45.0).toFloat()
        val xyBasisX = Vec3(cos(thetaRad), 0f, -sin(thetaRad))
        val xyBasisY = Vec3(0f, 1f, 0f)
        val xyBasisZ = Vec3(sin(thetaRad), 0f, cos(thetaRad))
        val xyVerts = listOf(
            Vec3(-1.5f, -1.0f, 0f),
            Vec3(1.5f, -1.0f, 0f),
            Vec3(1.5f, 1.0f, 0f),
            Vec3(-1.5f, 1.0f, 0f),
        )
        val indices = listOf(0, 1, 2, 0, 2, 3)

        val xyPlane = PlaneSnapEngine.extractPlaneFromAnchorData(
            uuidString = "xy-wall",
            anchorPos = Vec3(-1f, 1.4f, -1.5f),
            basisX = xyBasisX,
            basisY = xyBasisY,
            basisZ = xyBasisZ,
            localVertices = xyVerts,
            indices = indices,
            boundingBoxWidth = 3.0f,
            boundingBoxHeight = 2.0f,
            isSystemVertical = true,
            isSystemHorizontalUp = false,
            semanticLabel = "WALL",
        )
        assertEquals(KitchenSurfaceKind.VERTICAL_WALL, xyPlane.surfaceKind)
        assertEquals(sin(thetaRad), xyPlane.normalX, 0.01f)
        assertEquals(0f, xyPlane.normalY, 0.01f)
        assertEquals(cos(thetaRad), xyPlane.normalZ, 0.01f)
        assertEquals(3.0f, xyPlane.extentWidth, 0.05f)
        assertEquals(2.0f, xyPlane.verticalExtent, 0.05f)

        // 2. AR-style XZ local plane (y = 0) stood vertically via +90 deg X rotation, then yawed -30 deg around Y
        val yawRad = Math.toRadians(-30.0).toFloat()
        val cy = cos(yawRad)
        val sy = sin(yawRad)
        // Rotating local axes by Ry(-30) * Rx(+90):
        // local +X = (1,0,0) -> (cy, 0, -sy)
        // local +Y = (0,1,0) -> Rx(+90) => (0,0,1) -> Ry(-30) => (sy, 0, cy)  <-- geometric normal!
        // local +Z = (0,0,1) -> Rx(+90) => (0,-1,0) -> Ry(-30) => (0, -1, 0)
        val xzVerts = listOf(
            Vec3(-1.8f, 0f, -1.1f),
            Vec3(1.8f, 0f, -1.1f),
            Vec3(1.8f, 0f, 1.1f),
            Vec3(-1.8f, 0f, 1.1f),
        )
        val xzPlane = PlaneSnapEngine.extractPlaneFromAnchorData(
            uuidString = "xz-wall",
            anchorPos = Vec3(0.8f, 1.4f, -1.6f),
            basisX = Vec3(cy, 0f, -sy),
            basisY = Vec3(sy, 0f, cy),
            basisZ = Vec3(0f, -1f, 0f),
            localVertices = xzVerts,
            indices = indices,
            boundingBoxWidth = 3.6f,
            boundingBoxHeight = 2.2f,
            isSystemVertical = true,
            isSystemHorizontalUp = false,
            semanticLabel = "WALL",
        )
        assertEquals(KitchenSurfaceKind.VERTICAL_WALL, xzPlane.surfaceKind)
        // World normal (regardless of winding sign) must be parallel to (sy, 0, cy), never rotated 90 degrees!
        assertEquals(0f, xzPlane.normalY, 0.01f)
        val parallelDot = kotlin.math.abs(xzPlane.normalX * sy + xzPlane.normalZ * cy)
        assertEquals(1.0f, parallelDot, 0.01f)
        assertEquals(3.6f, xzPlane.extentWidth, 0.05f)
        assertEquals(2.2f, xzPlane.verticalExtent, 0.05f)
    }

    @Test
    fun computeKitchenWallMountLayout_returnsNullWhenOnlyHorizontalFloorsExist() {
        val floor = DetectedKitchenPlane(
            uuidString = "floor-only",
            centerX = 0f,
            centerY = 0f,
            centerZ = 0f,
            normalX = 0f,
            normalY = 1f,
            normalZ = 0f,
            extentWidth = 4.0f,
            extentDepth = 4.0f,
            semanticLabel = "FLOOR",
            isSystemHorizontalUp = true,
        )

        val layout = PlaneSnapEngine.computeKitchenWallMountLayout(
            viewerPos = Vec3(0f, 1.4f, 0f),
            viewerForward = Vec3(0f, 0f, -1f),
            planes = listOf(floor),
        )
        assertNull(layout)
    }

    @Test
    fun computeKitchenWallMountLayout_ignoresHugeRearWallBehindUser() {
        val smallFrontBacksplash = DetectedKitchenPlane(
            uuidString = "front-backsplash",
            centerX = 0f,
            centerY = 1.4f,
            centerZ = -1.1f,
            normalX = 0f,
            normalY = 0f,
            normalZ = 1f,
            extentWidth = 1.4f,
            extentDepth = 1.2f,
            semanticLabel = "WALL",
            verticalExtent = 1.2f,
            isSystemVertical = true,
        )
        val hugeRearWall = DetectedKitchenPlane(
            uuidString = "rear-living-wall",
            centerX = 0f,
            centerY = 1.4f,
            centerZ = 2.2f,
            normalX = 0f,
            normalY = 0f,
            normalZ = -1f,
            extentWidth = 5.0f,
            extentDepth = 2.8f,
            semanticLabel = "WALL",
            verticalExtent = 2.8f,
            isSystemVertical = true,
        )

        val layout = PlaneSnapEngine.computeKitchenWallMountLayout(
            viewerPos = Vec3(0f, 1.4f, 0f),
            viewerForward = Vec3(0f, 0f, -1f),
            planes = listOf(smallFrontBacksplash, hugeRearWall),
        )
        assertNotNull(layout)
        assertEquals("front-backsplash", layout!!.wallUuid)
    }
}
