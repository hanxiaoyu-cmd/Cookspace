package com.pico.cookassistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.model.StepActivityType
import com.pico.cookassistant.domain.scheduler.ScheduledStepEntry
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.MainNavTab
import com.pico.cookassistant.ui.components.CustomTimerPickerSheet
import com.pico.cookassistant.ui.components.InteractiveTimerComposer
import com.pico.cookassistant.ui.components.SpatialTimerDialCard
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TitleAlignment
import com.pico.spatial.ui.design.TitleBar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimersScreen(state: CookingStateHolder) {
    val hasSelectedDishes = state.selectedRecipes.isNotEmpty()
    val plan = state.currentSchedulePlan
    var pendingEntryForTimer by remember { mutableStateOf<ScheduledStepEntry?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TitleBar(
            modifier = Modifier.fillMaxWidth(),
            titleAlignment = TitleAlignment.Center,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("排程与计时器", fontWeight = FontWeight.Bold)
                    Text(
                        text = if (hasSelectedDishes) {
                            "总计 ${TimeFormat.formatHumanDuration(plan.parallelTotalSeconds)} · 较顺序做菜省 ${TimeFormat.formatHumanDuration(plan.savedSeconds)}"
                        } else {
                            "自由调节厨房多锅计时器，或选菜生成并行时间线"
                        },
                        style = PicoTheme.typography.bodySmall,
                        color = if (hasSelectedDishes) KitchenColors.adaptiveSage() else PicoTheme.colorScheme.labelSecondary,
                    )
                }
            },
            trailingActions = {
                if (hasSelectedDishes) {
                    Button(
                        onClick = { state.recordCookingCheckIn() },
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) {
                        Text("完成打卡", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 32.dp, end = 32.dp, top = 0.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Standalone interactive user-adjustable kitchen timer tool
            InteractiveTimerComposer(
                selectedSeconds = state.customTimerDraftSeconds,
                onSecondsChange = { state.customTimerDraftSeconds = it },
                onStartTimer = { sec, zone ->
                    state.startNamedTimer("$zone 计时", sec, potZoneLabel = zone)
                },
                compact = false,
                accentColor = KitchenColors.adaptiveChampagne(),
            )

            // Active concurrent timers
            if (state.activeTimers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "进行中的计时（${state.activeTimers.size}）",
                        style = PicoTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val pairs = state.activeTimers.chunked(2)
                    pairs.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            rowItems.forEach { timer ->
                                Box(modifier = Modifier.weight(1f)) {
                                    SpatialTimerDialCard(timer = timer, state = state)
                                }
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Dish start-offset pills & parallel timeline
            if (!hasSelectedDishes) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            elevationZ = 8f,
                            cornerRadius = 24.dp,
                            tone = GlassSurfaceTone.STANDARD,
                        )
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("尚未选择要排程的菜品", style = PicoTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "前往「菜谱」页轻捏勾选今天想做的菜，即可自动生成多锅并行时间轴。",
                        style = PicoTheme.typography.bodySmall,
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                    Button(
                        onClick = { state.selectedTabIndex = MainNavTab.RECIPES.ordinal },
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) {
                        Text("去菜谱库选菜", fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    plan.recipes.forEach { dish ->
                        val offsetSec = plan.dishStartOffsetsSeconds[dish.id] ?: 0
                        Row(
                            modifier = Modifier
                                .liquidGlassSurface(
                                    elevationZ = 6f,
                                    cornerRadius = 999.dp,
                                    tone = GlassSurfaceTone.STANDARD,
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = dish.title,
                                style = PicoTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PicoTheme.colorScheme.labelPrimary,
                            )
                            Text(
                                text = if (offsetSec == 0) "立即开做" else "T+${TimeFormat.formatClock(offsetSec)} 穿插",
                                style = PicoTheme.typography.bodyTiny,
                                color = if (offsetSec == 0) KitchenColors.ChampagneAccent else KitchenColors.SageCrystal,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "交错烹饪时间轴",
                        style = PicoTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    plan.timelineEntries.forEach { entry ->
                        ScheduledTimelineCard(
                            entry = entry,
                            state = state,
                            onOpenCustomTimer = { pendingEntryForTimer = entry },
                        )
                    }
                }
            }

            if (state.cookingHistory.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "最近打卡",
                        style = PicoTheme.typography.titleSmall,
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                    val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                    state.cookingHistory.take(4).forEach { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    elevationZ = 2f,
                                    cornerRadius = 16.dp,
                                    tone = GlassSurfaceTone.RECESSED,
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${fmt.format(Date(rec.completedAtEpochMs))} · ${rec.recipeTitles.joinToString(" + ")}",
                                style = PicoTheme.typography.bodySmall,
                                color = PicoTheme.colorScheme.labelPrimary,
                            )
                            Text(
                                text = "约 ${rec.elapsedMinutes} 分钟 · 省 ${TimeFormat.formatHumanDuration(rec.savedParallelSeconds)}",
                                style = PicoTheme.typography.bodyTiny,
                                color = KitchenColors.SageCrystal,
                            )
                        }
                    }
                }
            }
        }
    }

    val targetEntry = pendingEntryForTimer
    if (targetEntry != null) {
        CustomTimerPickerSheet(
            initialSeconds = targetEntry.step.durationSeconds,
            title = "设定「${targetEntry.step.title}」计时",
            onDismiss = { pendingEntryForTimer = null },
            onConfirmStart = { pickedSec ->
                state.startNamedTimer(
                    label = "${targetEntry.recipeTitle} · ${targetEntry.step.title}",
                    durationSeconds = pickedSec,
                    recipeId = targetEntry.recipeId,
                    stepIndex = targetEntry.stepIndex,
                )
            },
        )
    }
}

@Composable
private fun ScheduledTimelineCard(
    entry: ScheduledStepEntry,
    state: CookingStateHolder,
    onOpenCustomTimer: () -> Unit,
) {
    val isPassive = entry.step.activityType == StepActivityType.PASSIVE
    val accent = if (isPassive) KitchenColors.SageCrystal else KitchenColors.ChampagneAccent
    val tone = if (isPassive) GlassSurfaceTone.ACCENT_SAGE else GlassSurfaceTone.STANDARD

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                elevationZ = if (isPassive) 6f else 10f,
                cornerRadius = 20.dp,
                tone = tone,
                interactiveHover = true,
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(42.dp)
                .background(accent, RoundedCornerShape(999.dp)),
        )

        Column(
            modifier = Modifier.width(114.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "${TimeFormat.formatClock(entry.startSecond)} – ${TimeFormat.formatClock(entry.endSecond)}",
                style = PicoTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
            Text(
                text = if (isPassive) "可并行等待" else "主动操作",
                style = PicoTheme.typography.bodyTiny,
                color = PicoTheme.colorScheme.labelTertiary,
            )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "${entry.recipeTitle} · ${entry.step.title}",
                style = PicoTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = PicoTheme.colorScheme.labelPrimary,
            )
            Text(
                text = "${entry.step.heatLevel} · ${entry.step.instruction}",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 2,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    state.jumpToRecipeStep(
                        recipeId = entry.recipeId,
                        stepIndex = entry.stepIndex,
                        switchToGuideTab = true,
                    )
                },
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.GlassControlFill,
                    contentColor = PicoTheme.colorScheme.labelPrimary,
                ),
            ) {
                Text("跟做")
            }

            Button(
                onClick = onOpenCustomTimer,
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.PearlPrimary,
                    contentColor = KitchenColors.InkDark,
                ),
            ) {
                Text("设计时", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
