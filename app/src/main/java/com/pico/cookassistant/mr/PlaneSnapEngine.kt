package com.pico.cookassistant.mr

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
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
    val verticalExtent: Float = extentDepth,
    val isSystemVertical: Boolean = false,
    val isSystemHorizontalUp: Boolean = false,
) {
    val areaSqMeters: Float
        get() = extentWidth.coerceAtLeast(0.1f) * verticalExtent.coerceAtLeast(0.1f)

    val surfaceKind: KitchenSurfaceKind
        get() {
            if (isSystemVertical) return KitchenSurfaceKind.VERTICAL_WALL
            if (isSystemHorizontalUp) return KitchenSurfaceKind.HORIZONTAL_COUNTERTOP
            val upper = semanticLabel.uppercase()
            return when {
                (
                    upper.contains("WALL") ||
                        upper.contains("CABINET") ||
                        upper.contains("REFRIGERATOR") ||
                        upper.contains("SCREEN") ||
                        upper.contains("VIRTUAL_WALL") ||
                        upper.contains("WALL_ART") ||
                        upper.contains("WINDOW") ||
                        upper.contains("DOOR")
                    ) && abs(normalY) <= 0.45f -> KitchenSurfaceKind.VERTICAL_WALL
                upper.contains("TABLE") -> KitchenSurfaceKind.HORIZONTAL_COUNTERTOP
                normalY >= 0.72f -> KitchenSurfaceKind.HORIZONTAL_COUNTERTOP
                abs(normalY) <= 0.38f -> KitchenSurfaceKind.VERTICAL_WALL
                else -> KitchenSurfaceKind.OTHER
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

data class MountedNodePose(
    val position: Vec3,
    val yawDegrees: Float,
    val pitchDegrees: Float = 0f,
    val scale: Float = 1.0f,
) {
    val yawRadians: Float
        get() = Math.toRadians(yawDegrees.toDouble()).toFloat()
}

data class KitchenWallMountLayout(
    val wallUuid: String,
    val wallArea: Float,
    val counterUuid: String?,
    val lateralOffsetOnWall: Float,
    val mountOffsetYFromWallCenter: Float,
    val stepPose: MountedNodePose,
    val videoPose: MountedNodePose,
    val dockPose: MountedNodePose,
    val clockPoses: List<MountedNodePose>,
)

/**
 * Spatial plane extraction, largest-nearby-wall mounting, and flush drag snapping for Full-Space MR.
 */
object PlaneSnapEngine {
    const val WALL_SNAP_THRESHOLD_METERS = 0.38f
    const val COUNTERTOP_SNAP_THRESHOLD_METERS = 0.28f
    const val WALL_STANDOFF_METERS = 0.022f
    const val COUNTERTOP_BEACON_OFFSET_Y = 0.09f

    /**
     * Derives world-space plane center, exact geometric normal, horizontal width, and vertical height
     * directly from a runtime [PlaneAnchor]'s local mesh vertices/indices and transform basis,
     * eliminating XY-vs-XZ local axis convention guesswork.
     */
    fun extractPlaneFromAnchorData(
        uuidString: String,
        anchorPos: Vec3,
        basisX: Vec3,
        basisY: Vec3,
        basisZ: Vec3,
        localVertices: List<Vec3>,
        indices: List<Int>,
        boundingBoxWidth: Float,
        boundingBoxHeight: Float,
        isSystemVertical: Boolean,
        isSystemHorizontalUp: Boolean,
        semanticLabel: String,
    ): DetectedKitchenPlane {
        fun toWorld(v: Vec3): Vec3 = anchorPos + basisX * v.x + basisY * v.y + basisZ * v.z

        var worldCenter = anchorPos
        var worldNormal: Vec3
        var horizWidth = boundingBoxWidth.coerceAtLeast(0.1f)
        var vertHeight = boundingBoxHeight.coerceAtLeast(0.1f)

        if (localVertices.size >= 3) {
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var minZ = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            var maxZ = -Float.MAX_VALUE
            for (v in localVertices) {
                if (v.x < minX) minX = v.x
                if (v.y < minY) minY = v.y
                if (v.z < minZ) minZ = v.z
                if (v.x > maxX) maxX = v.x
                if (v.y > maxY) maxY = v.y
                if (v.z > maxZ) maxZ = v.z
            }
            val localMid = Vec3(
                (minX + maxX) * 0.5f,
                (minY + maxY) * 0.5f,
                (minZ + maxZ) * 0.5f,
            )
            worldCenter = toWorld(localMid)

            var bestCross = Vec3(0f, 0f, 0f)
            var bestCrossLenSq = 0f

            if (indices.size >= 3) {
                var i = 0
                while (i + 2 < indices.size) {
                    val i0 = indices[i]
                    val i1 = indices[i + 1]
                    val i2 = indices[i + 2]
                    if (i0 in localVertices.indices && i1 in localVertices.indices && i2 in localVertices.indices) {
                        val c = (localVertices[i1] - localVertices[i0]) cross (localVertices[i2] - localVertices[i0])
                        val lenSq = c.dot(c)
                        if (lenSq > bestCrossLenSq) {
                            bestCrossLenSq = lenSq
                            bestCross = c
                        }
                    }
                    i += 3
                }
            }

            if (bestCrossLenSq <= 1e-8f) {
                val v0 = localVertices[0]
                val step = max(1, localVertices.size / 12)
                var j = 1
                while (j < localVertices.size) {
                    var k = j + step
                    while (k < localVertices.size) {
                        val c = (localVertices[j] - v0) cross (localVertices[k] - v0)
                        val lenSq = c.dot(c)
                        if (lenSq > bestCrossLenSq) {
                            bestCrossLenSq = lenSq
                            bestCross = c
                        }
                        k += step
                    }
                    j += step
                }
            }

            val localNormal = if (bestCrossLenSq > 1e-8f) {
                bestCross.normalized()
            } else {
                val spanX = maxX - minX
                val spanY = maxY - minY
                val spanZ = maxZ - minZ
                when {
                    spanZ <= spanX && spanZ <= spanY -> Vec3(0f, 0f, 1f)
                    spanY <= spanX && spanY <= spanZ -> Vec3(0f, 1f, 0f)
                    else -> Vec3(1f, 0f, 0f)
                }
            }

            worldNormal = (basisX * localNormal.x + basisY * localNormal.y + basisZ * localNormal.z).normalized()
            if (isSystemHorizontalUp && worldNormal.y < 0f) {
                worldNormal = worldNormal * -1f
            }

            val verticalCandidate = isSystemVertical || abs(worldNormal.y) <= 0.45f
            if (verticalCandidate) {
                val nFlatRaw = Vec3(worldNormal.x, 0f, worldNormal.z)
                if (nFlatRaw.length() > 1e-4f) {
                    val nFlat = nFlatRaw.normalized()
                    val wallRight = (Vec3(0f, 1f, 0f) cross nFlat).normalized()
                    var minH = Float.MAX_VALUE
                    var maxH = -Float.MAX_VALUE
                    var minV = Float.MAX_VALUE
                    var maxV = -Float.MAX_VALUE
                    for (lv in localVertices) {
                        val rel = toWorld(lv) - worldCenter
                        val h = rel.dot(wallRight)
                        val v = rel.y
                        minH = min(minH, h)
                        maxH = max(maxH, h)
                        minV = min(minV, v)
                        maxV = max(maxV, v)
                    }
                    horizWidth = (maxH - minH).coerceAtLeast(boundingBoxWidth.coerceAtMost(0.40f)).coerceAtLeast(0.1f)
                    vertHeight = (maxV - minV).coerceAtLeast(0.1f)
                }
            }
        } else {
            worldNormal = when {
                isSystemHorizontalUp -> Vec3(0f, 1f, 0f)
                isSystemVertical -> {
                    val chosen = if (abs(basisZ.y) <= abs(basisY.y)) basisZ else basisY
                    chosen.normalized()
                }
                else -> basisY.normalized()
            }
        }

        if (isSystemVertical) {
            val horizN = Vec3(worldNormal.x, 0f, worldNormal.z)
            if (horizN.length() > 1e-4f) {
                worldNormal = horizN.normalized()
            }
        }

        return DetectedKitchenPlane(
            uuidString = uuidString,
            centerX = worldCenter.x,
            centerY = worldCenter.y,
            centerZ = worldCenter.z,
            normalX = worldNormal.x,
            normalY = worldNormal.y,
            normalZ = worldNormal.z,
            extentWidth = horizWidth,
            extentDepth = boundingBoxHeight.coerceAtLeast(0.1f),
            semanticLabel = semanticLabel,
            verticalExtent = vertHeight,
            isSystemVertical = isSystemVertical,
            isSystemHorizontalUp = isSystemHorizontalUp,
        )
    }

    /**
     * Snaps a dragged MR panel flush onto the nearest vertical wall within [WALL_SNAP_THRESHOLD_METERS]
     * using strict plumb-vertical orientation (pitch = 0, roll = 0, outward horizontal normal).
     */
    fun snapPanelToVerticalWall(
        rawX: Float,
        rawY: Float,
        rawZ: Float,
        defaultYawDegrees: Float,
        planes: List<DetectedKitchenPlane>,
        viewerX: Float = 0f,
        viewerZ: Float = 0f,
    ): SnappedPose {
        var bestPlane: DetectedKitchenPlane? = null
        var bestSignedDist = Float.MAX_VALUE
        var bestAbsDist = Float.MAX_VALUE
        var bestNx = 0f
        var bestNz = 1f

        for (plane in planes) {
            if (plane.surfaceKind != KitchenSurfaceKind.VERTICAL_WALL) continue
            val flatLen = hypot(plane.normalX.toDouble(), plane.normalZ.toDouble()).toFloat()
            if (flatLen < 1e-4f) continue
            val nx = plane.normalX / flatLen
            val nz = plane.normalZ / flatLen

            val dx = rawX - plane.centerX
            val dy = rawY - plane.centerY
            val dz = rawZ - plane.centerZ
            val signedDist = dx * nx + dz * nz
            val absDist = abs(signedDist)

            val outN = if ((viewerX - plane.centerX) * nx + (viewerZ - plane.centerZ) * nz >= 0f) {
                Vec3(nx, 0f, nz)
            } else {
                Vec3(-nx, 0f, -nz)
            }
            val wallRight = (Vec3(0f, 1f, 0f) cross outN).normalized()
            val lateral = (rawX - plane.centerX) * wallRight.x + (rawZ - plane.centerZ) * wallRight.z

            val halfW = (plane.extentWidth * 0.5f).coerceAtLeast(0.45f) + 0.30f
            val halfH = (plane.verticalExtent * 0.5f).coerceAtLeast(0.45f) + 0.30f
            if (absDist <= WALL_SNAP_THRESHOLD_METERS &&
                abs(lateral) <= halfW &&
                abs(dy) <= halfH &&
                absDist < bestAbsDist
            ) {
                bestAbsDist = absDist
                bestSignedDist = signedDist
                bestPlane = plane
                bestNx = nx
                bestNz = nz
            }
        }

        val target = bestPlane ?: return SnappedPose(rawX, rawY, rawZ, defaultYawDegrees, null, null)

        val projX = rawX - bestSignedDist * bestNx
        val projZ = rawZ - bestSignedDist * bestNz

        val toUserX = viewerX - projX
        val toUserZ = viewerZ - projZ
        val dotToUser = toUserX * bestNx + toUserZ * bestNz
        val outNx = if (dotToUser >= 0f) bestNx else -bestNx
        val outNz = if (dotToUser >= 0f) bestNz else -bestNz

        val snappedX = projX + outNx * WALL_STANDOFF_METERS
        val snappedZ = projZ + outNz * WALL_STANDOFF_METERS
        val yawDeg = Math.toDegrees(atan2(outNx.toDouble(), outNz.toDouble())).toFloat()

        return SnappedPose(
            x = snappedX,
            y = rawY,
            z = snappedZ,
            yawDegrees = yawDeg,
            snappedToPlaneUuid = target.uuidString,
            snappedSurfaceLabel = "已磁吸贴合墙面",
        )
    }

    /**
     * Snaps a 3D alarm clock beacon upright onto a horizontal kitchen stove/countertop plane.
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
            if (plane.semanticLabel.contains("FLOOR", ignoreCase = true) && plane.centerY < 0.35f) continue
            val dy = abs(rawY - plane.centerY)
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
            snappedSurfaceLabel = "已吸附台面 (${target.semanticLabel.ifBlank { "水平面" }})",
        )
    }

    /**
     * Finds the largest nearby vertical wall (within 6.5m, prioritizing largest physical surface area
     * regardless of whether it is in front of or to the side of the stove, breaking equal-area ties toward
     * the front hemisphere) and mounts step/video/dock flush and plumb-vertical on it.
     */
    fun computeKitchenWallMountLayout(
        viewerPos: Vec3,
        viewerForward: Vec3,
        planes: List<DetectedKitchenPlane>,
        maxClockSlots: Int = 4,
    ): KitchenWallMountLayout? {
        val fwdRaw = Vec3(viewerForward.x, 0f, viewerForward.z)
        val fwdFlat = if (fwdRaw.length() > 1e-4f) fwdRaw.normalized() else Vec3(0f, 0f, -1f)

        var bestWall: DetectedKitchenPlane? = null
        var bestOutN = Vec3(0f, 0f, 1f)
        var bestWallRight = Vec3(1f, 0f, 0f)
        var bestScore = -1f

        for (plane in planes) {
            if (plane.surfaceKind != KitchenSurfaceKind.VERTICAL_WALL) continue
            if (maxOf(plane.extentWidth, plane.verticalExtent) < 0.45f) continue

            val nRaw = Vec3(plane.normalX, 0f, plane.normalZ)
            if (nRaw.length() < 1e-4f) continue
            val n = nRaw.normalized()

            val toViewer = Vec3(viewerPos.x - plane.centerX, 0f, viewerPos.z - plane.centerZ)
            val outN = if (toViewer.dot(n) >= 0f) n else n * -1f
            val wallRight = (Vec3(0f, 1f, 0f) cross outN).normalized()

            val toWall = Vec3(plane.centerX - viewerPos.x, 0f, plane.centerZ - viewerPos.z)
            val perpDist = abs(toViewer.dot(outN))
            val horizDist = toWall.length()
            if (horizDist > 4.20f || perpDist < 0.25f) continue

            // Reject walls clearly behind the user while still allowing front walls & L-kitchen side walls
            val forwardDot = toWall.normalized().dot(fwdFlat)
            if (forwardDot < -0.15f) continue

            val area = plane.areaSqMeters
            val inFront = toWall.dot(fwdFlat) > 0.28f && (fwdFlat * -1f).dot(outN) > 0.25f
            val frontTieBreak = if (inFront) 1.45f else 1.0f
            val score = (area / (1f + 0.14f * horizDist)) * frontTieBreak
            if (score > bestScore) {
                bestScore = score
                bestWall = plane
                bestOutN = outN
                bestWallRight = wallRight
            }
        }

        val wall = bestWall ?: return null
        val wallCenter = Vec3(wall.centerX, wall.centerY, wall.centerZ)

        // Determine anchor point on the wall: direct gaze ray hit if looking at this wall, else nearest projection of viewerPos
        val denom = fwdFlat.dot(bestOutN)
        val rawLateral = if (denom < -0.20f) {
            val tHit = (wallCenter - viewerPos).dot(bestOutN) / denom
            if (tHit in 0.30f..5.50f) {
                val hitPoint = viewerPos + fwdFlat * tHit
                (hitPoint - wallCenter).dot(bestWallRight)
            } else {
                (viewerPos - wallCenter).dot(bestWallRight)
            }
        } else {
            (viewerPos - wallCenter).dot(bestWallRight)
        }

        val halfSpan = (wall.extentWidth * 0.5f).coerceAtLeast(0.45f)
        val safeMargin = min(0.32f, halfSpan * 0.45f)
        val clampedLat = rawLateral.coerceIn(-halfSpan + safeMargin, halfSpan - safeMargin)

        val anchorXZ = Vec3(wall.centerX, 0f, wall.centerZ) + bestWallRight * clampedLat
        val wallDist = hypot(
            (anchorXZ.x - viewerPos.x).toDouble(),
            (anchorXZ.z - viewerPos.z).toDouble(),
        ).toFloat()

        val videoScale = (wallDist / 1.05f).coerceIn(0.95f, 1.50f)
        val stepScale = (wallDist / 1.15f).coerceIn(0.90f, 1.36f)
        val halfVert = (wall.verticalExtent * 0.5f).coerceAtLeast(0.45f)
        val minY = wall.centerY - halfVert + 0.25f
        val maxY = max(minY, wall.centerY + halfVert - 0.20f)
        val mountY = (viewerPos.y + 0.04f).coerceIn(minY, maxY)

        return buildLayoutOnWall(
            wall = wall,
            outN = bestOutN,
            wallRight = bestWallRight,
            viewerPos = viewerPos,
            lateralOffsetOnWall = clampedLat,
            mountOffsetYFromWallCenter = mountY - wall.centerY,
            stepScale = stepScale,
            videoScale = videoScale,
            planes = planes,
            maxClockSlots = maxClockSlots,
        )
    }

    /**
     * Re-projects already-latched wall panels after SLAM emits a refined [PlaneAnchor] update for [wall].
     */
    fun reprojectMountedWallLayout(
        wall: DetectedKitchenPlane,
        viewerPos: Vec3,
        lateralOffsetOnWall: Float,
        mountOffsetYFromWallCenter: Float,
        stepScale: Float,
        videoScale: Float,
        planes: List<DetectedKitchenPlane>,
        maxClockSlots: Int = 4,
    ): KitchenWallMountLayout {
        val nRaw = Vec3(wall.normalX, 0f, wall.normalZ)
        val n = if (nRaw.length() > 1e-4f) nRaw.normalized() else Vec3(0f, 0f, 1f)
        val toViewer = Vec3(viewerPos.x - wall.centerX, 0f, viewerPos.z - wall.centerZ)
        val outN = if (toViewer.dot(n) >= 0f) n else n * -1f
        val wallRight = (Vec3(0f, 1f, 0f) cross outN).normalized()

        val halfSpan = (wall.extentWidth * 0.5f).coerceAtLeast(0.45f)
        val safeMargin = min(0.32f, halfSpan * 0.45f)
        val clampedLat = lateralOffsetOnWall.coerceIn(-halfSpan + safeMargin, halfSpan - safeMargin)

        val halfVert = (wall.verticalExtent * 0.5f).coerceAtLeast(0.45f)
        val minOffset = -halfVert + 0.25f
        val maxOffset = max(minOffset, halfVert - 0.20f)
        val clampedOffsetY = mountOffsetYFromWallCenter.coerceIn(minOffset, maxOffset)

        return buildLayoutOnWall(
            wall = wall,
            outN = outN,
            wallRight = wallRight,
            viewerPos = viewerPos,
            lateralOffsetOnWall = clampedLat,
            mountOffsetYFromWallCenter = clampedOffsetY,
            stepScale = stepScale.coerceIn(0.70f, 1.85f),
            videoScale = videoScale.coerceIn(0.65f, 2.35f),
            planes = planes,
            maxClockSlots = maxClockSlots,
        )
    }

    private fun buildLayoutOnWall(
        wall: DetectedKitchenPlane,
        outN: Vec3,
        wallRight: Vec3,
        viewerPos: Vec3,
        lateralOffsetOnWall: Float,
        mountOffsetYFromWallCenter: Float,
        stepScale: Float,
        videoScale: Float,
        planes: List<DetectedKitchenPlane>,
        maxClockSlots: Int,
    ): KitchenWallMountLayout {
        val wallCenterFlat = Vec3(wall.centerX, 0f, wall.centerZ) + wallRight * lateralOffsetOnWall
        val wallYawRad = atan2(outN.x.toDouble(), outN.z.toDouble()).toFloat()
        val wallYawDeg = Math.toDegrees(wallYawRad.toDouble()).toFloat()

        val avgScale = ((videoScale + stepScale) * 0.5f).coerceIn(0.92f, 1.40f)
        val halfSpread = 0.31f * avgScale
        val mountY = wall.centerY + mountOffsetYFromWallCenter

        // Strictly coplanar, plumb-vertical poses aligned flush on the wall plane (pitch = 0)
        val stepPos = Vec3(wallCenterFlat.x, mountY, wallCenterFlat.z) -
            wallRight * halfSpread + outN * WALL_STANDOFF_METERS
        val videoPos = Vec3(wallCenterFlat.x, mountY, wallCenterFlat.z) +
            wallRight * halfSpread + outN * WALL_STANDOFF_METERS
        val dockPos = Vec3(wallCenterFlat.x, mountY - 0.33f * avgScale, wallCenterFlat.z) +
            outN * WALL_STANDOFF_METERS

        // Place 3D timer clocks on an adjacent horizontal countertop in front of the wall, or lower-right wall shelf
        var bestCounter: DetectedKitchenPlane? = null
        var bestCounterDist = Float.MAX_VALUE
        for (plane in planes) {
            if (plane.surfaceKind != KitchenSurfaceKind.HORIZONTAL_COUNTERTOP) continue
            if (plane.semanticLabel.contains("FLOOR", ignoreCase = true) && plane.centerY < viewerPos.y - 1.15f) {
                continue
            }
            if (plane.centerY !in (viewerPos.y - 1.15f)..(viewerPos.y - 0.16f)) continue
            val toCounter = Vec3(plane.centerX - wallCenterFlat.x, 0f, plane.centerZ - wallCenterFlat.z)
            if (toCounter.dot(outN) < -0.25f) continue

            val dist = hypot(toCounter.x.toDouble(), toCounter.z.toDouble()).toFloat()
            if (dist < bestCounterDist) {
                bestCounterDist = dist
                bestCounter = plane
            }
        }

        val clockY = bestCounter?.let { it.centerY + COUNTERTOP_BEACON_OFFSET_Y } ?: (mountY - 0.33f * avgScale)
        val clockOutOffset = if (bestCounter != null) 0.18f else 0.08f
        val maxLatSpread = bestCounter?.let { ((it.extentWidth * 0.5f) - 0.10f).coerceAtLeast(0.24f) } ?: 0.85f
        val clockPoses = List(maxClockSlots) { idx ->
            val rawLat = 0.16f + idx * 0.19f
            val clampedLat = rawLat.coerceIn(-maxLatSpread, maxLatSpread)
            MountedNodePose(
                position = Vec3(wallCenterFlat.x, clockY, wallCenterFlat.z) +
                    wallRight * clampedLat + outN * clockOutOffset,
                yawDegrees = wallYawDeg,
                pitchDegrees = 0f,
            )
        }

        return KitchenWallMountLayout(
            wallUuid = wall.uuidString,
            wallArea = wall.areaSqMeters,
            counterUuid = bestCounter?.uuidString,
            lateralOffsetOnWall = lateralOffsetOnWall,
            mountOffsetYFromWallCenter = mountOffsetYFromWallCenter,
            stepPose = MountedNodePose(position = stepPos, yawDegrees = wallYawDeg, pitchDegrees = 0f, scale = stepScale),
            videoPose = MountedNodePose(position = videoPos, yawDegrees = wallYawDeg, pitchDegrees = 0f, scale = videoScale),
            dockPose = MountedNodePose(position = dockPos, yawDegrees = wallYawDeg, pitchDegrees = 0f),
            clockPoses = clockPoses,
        )
    }
}
