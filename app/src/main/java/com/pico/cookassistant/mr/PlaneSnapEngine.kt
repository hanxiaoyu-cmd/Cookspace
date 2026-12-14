package com.pico.cookassistant.mr

import kotlin.math.atan2
import kotlin.math.sqrt

enum class KitchenSurfaceKind {
    VERTICAL_WALL,
    HORIZONTAL_COUNTERTOP,
    OTHER,
}

data class DetectedKitchenPlane(
    val uuidString: String,
    val centerX: Float,
    val centerY: Float,
    val centerZ: Float,
    val normalX: Float,
    val normalY: Float,
    val normalZ: Float,
    val extentWidth: Float,
    val extentDepth: Float,
    val semanticLabel: String,
) {
    val surfaceKind: KitchenSurfaceKind
        get() {
            val upper = semanticLabel.uppercase()
            return when {
                upper.contains("WALL") || upper.contains("CABINET") || upper.contains("REFRIGERATOR") || upper.contains("SCREEN") ->
                    KitchenSurfaceKind.VERTICAL_WALL
                upper.contains("TABLE") ->
                    KitchenSurfaceKind.HORIZONTAL_COUNTERTOP
                normalY >= 0.72f ->
                    KitchenSurfaceKind.HORIZONTAL_COUNTERTOP
                kotlin.math.abs(normalY) <= 0.32f ->
                    KitchenSurfaceKind.VERTICAL_WALL
                else ->
                    KitchenSurfaceKind.OTHER
            }
        }
}

data class SnappedPose(
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDegrees: Float,
    val snappedToPlaneUuid: String?,
    val snappedSurfaceLabel: String?,
)

/**
 * Phase 2: Plane snapping & surface-normal alignment engine for Full-Space MR kitchen panels and 3D pot beacons.
 */
object PlaneSnapEngine {
    const val WALL_SNAP_THRESHOLD_METERS = 0.28f
    const val COUNTERTOP_SNAP_THRESHOLD_METERS = 0.26f
    const val WALL_STANDOFF_METERS = 0.035f
    const val COUNTERTOP_BEACON_OFFSET_Y = 0.09f

    /**
     * Snaps a floating step/video panel to the nearest vertical kitchen wall or range-hood plane
     * and aligns its yaw to face outward along the plane normal toward the cook.
     */
    fun snapPanelToVerticalWall(
        rawX: Float,
        rawY: Float,
        rawZ: Float,
        defaultYawDegrees: Float,
        planes: List<DetectedKitchenPlane>,
    ): SnappedPose {
        var bestPlane: DetectedKitchenPlane? = null
        var bestSignedDist = Float.MAX_VALUE
        var bestAbsDist = Float.MAX_VALUE

        for (plane in planes) {
            if (plane.surfaceKind != KitchenSurfaceKind.VERTICAL_WALL) continue
            val len = sqrt(plane.normalX * plane.normalX + plane.normalY * plane.normalY + plane.normalZ * plane.normalZ)
            if (len < 1e-4f) continue
            val nx = plane.normalX / len
            val ny = plane.normalY / len
            val nz = plane.normalZ / len

            val dx = rawX - plane.centerX
            val dy = rawY - plane.centerY
            val dz = rawZ - plane.centerZ
            val signedDist = dx * nx + dy * ny + dz * nz
            val absDist = kotlin.math.abs(signedDist)

            // Check lateral bounds within plane extent + generous kitchen margin
            val lateralDistSq = (dx * dx + dy * dy + dz * dz) - signedDist * signedDist
            val maxRadius = (maxOf(plane.extentWidth, plane.extentDepth) * 0.75f).coerceAtLeast(0.65f)
            if (absDist <= WALL_SNAP_THRESHOLD_METERS && lateralDistSq <= maxRadius * maxRadius && absDist < bestAbsDist) {
                bestAbsDist = absDist
                bestSignedDist = signedDist
                bestPlane = plane.copy(normalX = nx, normalY = ny, normalZ = nz)
            }
        }

        val target = bestPlane ?: return SnappedPose(rawX, rawY, rawZ, defaultYawDegrees, null, null)
        // Project onto plane and offset outward toward user (origin side)
        val projX = rawX - bestSignedDist * target.normalX
        val projY = rawY - bestSignedDist * target.normalY
        val projZ = rawZ - bestSignedDist * target.normalZ

        // Ensure outward normal faces toward user (towards origin (0, y, 0))
        val toUserX = -projX
        val toUserZ = -projZ
        val dotToUser = toUserX * target.normalX + toUserZ * target.normalZ
        val outNx = if (dotToUser >= 0f) target.normalX else -target.normalX
        val outNz = if (dotToUser >= 0f) target.normalZ else -target.normalZ

        val snappedX = projX + outNx * WALL_STANDOFF_METERS
        val snappedZ = projZ + outNz * WALL_STANDOFF_METERS
        val yawRad = atan2(outNx.toDouble(), outNz.toDouble())
        val yawDeg = Math.toDegrees(yawRad).toFloat()

        return SnappedPose(
            x = snappedX,
            y = projY,
            z = snappedZ,
            yawDegrees = yawDeg,
            snappedToPlaneUuid = target.uuidString,
            snappedSurfaceLabel = "已磁吸贴合厨房墙面",
        )
    }

    /**
     * Snaps a 3D pot timer beacon upright onto a horizontal kitchen stove/countertop plane.
     */
    fun snapBeaconToHorizontalCountertop(
        rawX: Float,
        rawY: Float,
        rawZ: Float,
        planes: List<DetectedKitchenPlane>,
    ): SnappedPose {
        var bestPlane: DetectedKitchenPlane? = null
        var bestVerticalDist = Float.MAX_VALUE

        for (plane in planes) {
            if (plane.surfaceKind != KitchenSurfaceKind.HORIZONTAL_COUNTERTOP) continue
            // Ignore floor planes that are too low (< 0.35m above feet origin) so beacons prefer countertops/tables
            if (plane.semanticLabel.contains("FLOOR", ignoreCase = true) && plane.centerY < 0.35f) continue
            val dy = kotlin.math.abs(rawY - plane.centerY)
            val dx = rawX - plane.centerX
            val dz = rawZ - plane.centerZ
            val horizDist = sqrt(dx * dx + dz * dz)
            val maxRadius = (maxOf(plane.extentWidth, plane.extentDepth) * 0.8f).coerceAtLeast(0.6f)
            if (dy <= COUNTERTOP_SNAP_THRESHOLD_METERS && horizDist <= maxRadius && dy < bestVerticalDist) {
                bestVerticalDist = dy
                bestPlane = plane
            }
        }

        val target = bestPlane ?: return SnappedPose(rawX, rawY, rawZ, 0f, null, null)
        return SnappedPose(
            x = rawX,
            y = target.centerY + COUNTERTOP_BEACON_OFFSET_Y,
            z = rawZ,
            yawDegrees = 0f,
            snappedToPlaneUuid = target.uuidString,
            snappedSurfaceLabel = "已吸附台面 (${target.semanticLabel.ifBlank { "灶台水平面" }})",
        )
    }
}
