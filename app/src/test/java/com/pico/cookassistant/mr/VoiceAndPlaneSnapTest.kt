package com.pico.cookassistant.mr

import com.pico.cookassistant.voice.VoiceCommand
import com.pico.cookassistant.voice.VoiceCommandParser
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
    fun snapPanelToVerticalWall_alignsPositionAndOutwardYawAgainstKitchenWall() {
        val kitchenWall = DetectedKitchenPlane(
            uuidString = "wall-hood-01",
            centerX = 0f,
            centerY = 0.2f,
            centerZ = -1.20f,
            normalX = 0f,
            normalY = 0f,
            normalZ = 1f,
            extentWidth = 1.6f,
            extentDepth = 1.2f,
            semanticLabel = "WALL",
        )

        // Drag panel to z = -1.08m (12cm from wall, within 28cm threshold)
        val snapped = PlaneSnapEngine.snapPanelToVerticalWall(
            rawX = 0.1f,
            rawY = 0.25f,
            rawZ = -1.08f,
            defaultYawDegrees = 15f,
            planes = listOf(kitchenWall),
        )

        assertEquals("wall-hood-01", snapped.snappedToPlaneUuid)
        assertEquals(-1.20f + PlaneSnapEngine.WALL_STANDOFF_METERS, snapped.z, 0.001f)
        assertEquals(0f, snapped.yawDegrees, 0.5f)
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
        assertTrue(snapped.y > 0.85f)
        assertEquals(0.85f + PlaneSnapEngine.COUNTERTOP_BEACON_OFFSET_Y, snapped.y, 0.001f)
    }
}
