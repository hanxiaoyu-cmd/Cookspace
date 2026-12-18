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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.model.StepActivityType
import com.pico.cookassistant.domain.scheduler.ScheduledStepEntry
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.MainNavTab
import com.pico.cookassistant.ui.components.CustomTimerPickerSheet
import com.pico.cookassistant.ui.components.InteractiveTimerComposer
import com.pico.cookassistant.ui.components.KitchenMrEntryButton
import com.pico.cookassistant.ui.components.KitchenPrepSidebarButton
import com.pico.cookassistant.ui.components.SpatialTimerDialCard
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenRadii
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
fun TimersScreen(
    state: CookingStateHolder,
    onEnterMrWorkspace: () -> Unit,
) {
    val hasSelectedDishes = state.selectedRecipes.isNotEmpty()
    val plan = state.currentSchedulePlan
    var pendingEntryForTimer by remember { mutableStateOf<ScheduledStepEntry?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        TitleBar(
            modifier = Modifier.fillMaxWidth(),
            titleAlignment = TitleAlignment.Center,
            leadingGap = 12.dp,
            trailingGap = 8.dp,
            leadingActions = {
                KitchenPrepSidebarButton(state = state)
            },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "多锅排程与计时",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (hasSelectedDishes) {
                            if (plan.savedSeconds > 0) {
                                "并行总计 ${TimeFormat.formatHumanDuration(plan.parallelTotalSeconds)} · 较顺序做菜省 ${TimeFormat.formatHumanDuration(plan.savedSeconds)}"
                            } else {
                                "已选 ${state.selectedRecipes.size} 道 · 总计 ${TimeFormat.formatHumanDuration(plan.parallelTotalSeconds)}"
                            }
                        } else {
                            "多锅并行计时器与交错时间轴"
                        },
                        style = PicoTheme.typography.bodySmall,
                        color = if (hasSelectedDishes) KitchenColors.adaptiveSage() else PicoTheme.colorScheme.labelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            trailingActions = {
                if (hasSelectedDishes) {
                    Button(
                        onClick = { state.completeCurrentDishCheckIn() },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) {
                        Text("出锅打卡")
                    }
                }
                KitchenMrEntryButton(onEnterMrWorkspace = onEnterMrWorkspace)
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 32.dp, end = 32.dp, top = 0.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Zone 1: Active concurrent timers & quick timer creator
            if (state.activeTimers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "进行中的计时（${state.activeTimers.size}）",
                            style = PicoTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Button(
                            onClick = { state.clearCompletedTimers() },
                            size = ButtonDefaults.Small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.GlassControlSubtle,
                                contentColor = PicoTheme.colorScheme.labelSecondary,
                            ),
                        ) {
                            Text("清理已完成")
                        }
                    }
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

            InteractiveTimerComposer(
                selectedSeconds = state.customTimerDraftSeconds,
                onSecondsChange = { state.customTimerDraftSeconds = it },
                onStartTimer = { sec, label, zone ->
                    state.startNamedTimer(label, sec, potZoneLabel = zone)
                },
                compact = false,
                accentColor = KitchenColors.adaptiveChampagne(),
            )

            // Zone 2: Multi-Dish Parallel Timeline
            if (!hasSelectedDishes) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            cornerRadius = KitchenRadii.Card,
                            tone = GlassSurfaceTone.STANDARD,
                        )
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("尚未选择要排程的菜品", style = PicoTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "前往「菜谱库」点击右上角「加入菜单」勾选 2 道以上菜品（如红烧肉 + 番茄炒蛋），即可自动生成零双手冲突的并行时间线。",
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
                        Text("去菜谱库挑菜", fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "交错烹饪时间轴",
                            style = PicoTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (state.selectedRecipes.size < 2) {
                            Button(
                                onClick = { state.selectedTabIndex = MainNavTab.RECIPES.ordinal },
                                size = ButtonDefaults.Small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KitchenColors.SageGlow,
                                    contentColor = KitchenColors.adaptiveSage(),
                                ),
                            ) {
                                Text("+ 再加一道菜体验并行省时")
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        plan.recipes.forEach { dish ->
                            val offsetSec = plan.dishStartOffsetsSeconds[dish.id] ?: 0
                            Row(
                                modifier = Modifier
                                    .liquidGlassSurface(
                                        cornerRadius = KitchenRadii.Pill,
                                        tone = GlassSurfaceTone.STANDARD,
                                    )
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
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
                                    text = if (offsetSec == 0) "T+00:00 开锅" else "T+${TimeFormat.formatClock(offsetSec)} 穿插",
                                    style = PicoTheme.typography.bodyTiny,
                                    color = if (offsetSec == 0) KitchenColors.adaptiveChampagne() else KitchenColors.adaptiveSage(),
                                )
                            }
                        }
                    }

                    plan.timelineEntries.forEach { entry ->
                        val isCurrentStep = entry.recipeId == state.activeGuideRecipe?.id &&
                            entry.stepIndex == state.activeGuideStepIndex
                        ScheduledTimelineCard(
                            entry = entry,
                            isCurrentActive = isCurrentStep,
                            state = state,
                            onOpenCustomTimer = { pendingEntryForTimer = entry },
                        )
                    }
                }
            }

            // Zone 3: Recent Cooking History & Taste Notes
            if (state.cookingHistory.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "烹饪档案与口味备注",
                        style = PicoTheme.typography.titleSmall,
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                    val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
                    state.cookingHistory.take(5).forEach { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassSurface(
                                    cornerRadius = KitchenRadii.Inner,
                                    tone = GlassSurfaceTone.RECESSED,
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${fmt.format(Date(rec.completedAtEpochMs))} · ${rec.recipeTitles.joinToString(" + ")}",
                                    style = PicoTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PicoTheme.colorScheme.labelPrimary,
                                )
                                if (rec.notes.isNotBlank()) {
                                    Text(
                                        text = "备注：${rec.notes}",
                                        style = PicoTheme.typography.bodyTiny,
                                        color = KitchenColors.adaptiveChampagne(),
                                    )
                                }
                            }
                            Text(
                                text = if (rec.savedParallelSeconds > 0) {
                                    "约 ${rec.elapsedMinutes} 分钟 · 省 ${TimeFormat.formatHumanDuration(rec.savedParallelSeconds)}"
                                } else {
                                    "约 ${rec.elapsedMinutes} 分钟"
                                },
                                style = PicoTheme.typography.bodyTiny,
                                color = KitchenColors.adaptiveSage(),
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
    isCurrentActive: Boolean,
    state: CookingStateHolder,
    onOpenCustomTimer: () -> Unit,
) {
    val isPassive = entry.step.activityType == StepActivityType.PASSIVE
    val accent = if (isPassive) KitchenColors.adaptiveSage() else KitchenColors.adaptiveChampagne()
    val tone = when {
        isCurrentActive -> GlassSurfaceTone.ELEVATED
        isPassive -> GlassSurfaceTone.ACCENT_SAGE
        else -> GlassSurfaceTone.STANDARD
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                elevationZ = if (isCurrentActive) 8f else 0f,
                cornerRadius = KitchenRadii.Card,
                tone = tone,
                customAccent = if (isCurrentActive) accent else null,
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
                .background(accent, RoundedCornerShape(KitchenRadii.Pill)),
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
                text = if (isPassive) "可并行等待" else "占双手操作",
                style = PicoTheme.typography.bodyTiny,
                color = PicoTheme.colorScheme.labelSecondary,
            )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "${entry.recipeTitle} · ${entry.step.title}" + if (isCurrentActive) "（当前）" else "",
                style = PicoTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = PicoTheme.colorScheme.labelPrimary,
            )
            Text(
                text = "${entry.step.heatLevel} · ${entry.step.instruction}",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
                Text("计时", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
