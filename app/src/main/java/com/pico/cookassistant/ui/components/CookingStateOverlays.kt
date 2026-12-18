package com.pico.cookassistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.model.CookingHistoryRecord
import com.pico.cookassistant.domain.timer.TimerRiskStatus
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.KitchenRadii
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.cookassistant.ui.theme.mrReadablePill
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

/**
 * Shared Pause / Interruption Card usable in both Planar Sheet and Full-Space MR Step Panel.
 */
@Composable
fun CookingPausedOverlayCard(
    state: CookingStateHolder,
    inMrStage: Boolean,
    onExitAction: () -> Unit,
) {
    val activeCount = state.activeTimers.count {
        it.status == TimerRiskStatus.RUNNING || it.status == TimerRiskStatus.PAUSED
    }
    val primaryText = PicoTheme.colorScheme.labelPrimary
    val secondaryText = PicoTheme.colorScheme.labelSecondary
    val amberTint = KitchenColors.adaptiveAmber()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = KitchenIcons.PauseCircle,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = amberTint,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "烹饪已暂停",
                    style = PicoTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = primaryText,
                )
                Text(
                    text = state.activeGuideRecipe?.let { "《${it.title}》 · 第 ${state.activeGuideStepIndex + 1} 步" }
                        ?: "当前烹饪已暂离冻结",
                    style = PicoTheme.typography.bodySmall,
                    color = secondaryText,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    cornerRadius = KitchenRadii.Inner,
                    tone = GlassSurfaceTone.ACCENT_WARM,
                )
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = KitchenIcons.ShieldAlert,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = amberTint,
            )
            Text(
                text = "暂离安全提示：离开灶台前请确认已关火或调至安全小火。已为您冻结 ${activeCount} 路计时器与教学视频。",
                style = PicoTheme.typography.bodySmall,
                color = primaryText,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = onExitAction,
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.GlassControlFill,
                    contentColor = primaryText,
                ),
            ) {
                Text(if (inMrStage) "回主页" else "退出跟做")
            }
            Button(
                modifier = Modifier.weight(1.3f),
                onClick = { state.resumeCookingSession() },
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.PearlPrimary,
                    contentColor = KitchenColors.InkDark,
                ),
                leadingIcon = {
                    Icon(
                        painter = KitchenIcons.PlayTriangle,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                },
            ) {
                Text("继续烹饪", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * Shared Dish Completion & Taste-Note Summary Card usable in both Planar Sheet and Full-Space MR.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookingCompletionOverlayCard(
    record: CookingHistoryRecord,
    state: CookingStateHolder,
    inMrStage: Boolean,
) {
    val primaryText = PicoTheme.colorScheme.labelPrimary
    val secondaryText = PicoTheme.colorScheme.labelSecondary
    val sageTint = KitchenColors.adaptiveSage()
    val hasDoneTimers = state.activeTimers.any {
        it.status == TimerRiskStatus.COMPLETED || it.status == TimerRiskStatus.OVERTIME
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = KitchenIcons.CheckMark,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = sageTint,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "完成出锅 · ${record.recipeTitles.joinToString(" + ")}",
                    style = PicoTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = primaryText,
                )
                Text(
                    text = "预计耗时约 ${record.elapsedMinutes} 分钟",
                    style = PicoTheme.typography.bodySmall,
                    color = sageTint,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "快速记录本次口味（记录至烹饪档案）：",
                style = PicoTheme.typography.labelMedium,
                color = secondaryText,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("味道很赞", "下次少盐", "火候刚好", "可再微辣", "加入拿手菜").forEach { note ->
                    ButtonChip(
                        label = { Text(note) },
                        onClick = { state.updateCompletedSummaryNote(note) },
                    )
                }
            }
            if (record.notes.isNotBlank()) {
                Text(
                    text = "当前备注：${record.notes}",
                    style = PicoTheme.typography.bodySmall,
                    color = KitchenColors.adaptiveChampagne(),
                    modifier = Modifier
                        .background(
                            KitchenColors.GlassControlSubtle,
                            RoundedCornerShape(10.dp),
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (hasDoneTimers) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { state.clearCompletedTimers() },
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = primaryText,
                    ),
                ) {
                    Text("清理已完成计时")
                }
            }

            Button(
                modifier = Modifier.weight(1.2f),
                onClick = { state.dismissCompletedSummary(clearFinishedTimers = true) },
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.PearlPrimary,
                    contentColor = KitchenColors.InkDark,
                ),
            ) {
                Text(if (inMrStage) "完成收工" else "完成并回菜谱库", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
