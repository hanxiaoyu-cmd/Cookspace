package com.pico.cookassistant.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.data.local.SampleRecipes
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.model.StepActivityType
import com.pico.cookassistant.domain.scheduler.CookingScheduler
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.MainNavTab
import com.pico.cookassistant.ui.components.CustomTimerPickerSheet
import com.pico.cookassistant.ui.components.StepVisualCard
import com.pico.cookassistant.ui.theme.DishThemeExtractor
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.LinearProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.design.TitleAlignment
import com.pico.spatial.ui.design.TitleBar
import com.pico.spatial.ui.design.ToggleableChip
import com.pico.spatial.ui.design.windows.Sheet
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CookingGuideScreen(
    state: CookingStateHolder,
    onEnterMrWorkspace: () -> Unit,
) {
    val recipe = state.activeGuideRecipe
    val step = state.activeGuideStep
    var showCopilotSheet by remember { mutableStateOf(false) }
    var showEquipmentSheet by remember { mutableStateOf(false) }
    var showTimerSheet by remember { mutableStateOf(false) }

    if (recipe == null || step == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            TitleBar(
                modifier = Modifier.fillMaxWidth(),
                titleAlignment = TitleAlignment.Center,
                title = { Text("空间跟做", fontWeight = FontWeight.Bold) },
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .width(440.dp)
                        .liquidGlassSurface(
                            elevationZ = 10f,
                            cornerRadius = 26.dp,
                            tone = GlassSurfaceTone.STANDARD,
                        )
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "尚未选择跟做菜品",
                        style = PicoTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "先去「菜谱」画廊挑选一道想做的菜，或搜索导入 B站实操教程即可开始空间跟做。",
                        style = PicoTheme.typography.bodyMediumMultiline,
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
                        Text("去菜谱画廊挑菜", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        return
    }

    val stepIndex = state.activeGuideStepIndex
    val remSec = CookingScheduler.estimateRemainingSeconds(recipe, stepIndex)
    val isLastStep = stepIndex >= recipe.steps.lastIndex
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val animatedDishAccent by animateColorAsState(
        targetValue = dishPalette.accent,
        animationSpec = tween(durationMillis = 600),
        label = "GuideDishAccent",
    )
    val animatedTextAccent by animateColorAsState(
        targetValue = dishPalette.adaptiveTextColor(),
        animationSpec = tween(durationMillis = 600),
        label = "GuideTextAccent",
    )

    var userTimerSeconds by remember(recipe.id, stepIndex, step.durationSeconds) {
        mutableIntStateOf(step.durationSeconds.coerceIn(10, 1800))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TitleBar(
            modifier = Modifier.fillMaxWidth(),
            titleAlignment = TitleAlignment.Center,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(recipe.title, fontWeight = FontWeight.Bold)
                    Text(
                        text = "步骤 ${stepIndex + 1} / ${recipe.steps.size} · 预计还剩 ${TimeFormat.formatHumanDuration(remSec)}",
                        style = PicoTheme.typography.bodySmall,
                        color = animatedTextAccent,
                        fontWeight = FontWeight.Medium,
                    )
                }
            },
            trailingActions = {
                Button(
                    onClick = { showEquipmentSheet = true },
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlSubtle,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                    leadingIcon = {
                        Icon(
                            painter = KitchenIcons.StoveBurner,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                ) {
                    Text("灶具")
                }
                Button(
                    onClick = { showCopilotSheet = true },
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                    leadingIcon = {
                        Icon(
                            painter = KitchenIcons.SparkleAi,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text("AI 大厨")
                }
                Button(
                    onClick = onEnterMrWorkspace,
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.PearlPrimary,
                        contentColor = KitchenColors.InkDark,
                    ),
                    leadingIcon = {
                        Icon(
                            painter = KitchenIcons.SpatialCube,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text("MR 实景", fontWeight = FontWeight.SemiBold)
                }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 32.dp, end = 32.dp, top = 0.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (state.isRecalibratingTiming) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            elevationZ = 12f,
                            cornerRadius = 18.dp,
                            tone = GlassSurfaceTone.ACCENT_ICE,
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "AI 正在结合「${state.equipmentProfile.shortSummary}」重新校准本菜参考时长…",
                        style = PicoTheme.typography.bodyMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1.04f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    StepVisualCard(
                        recipe = recipe,
                        step = step,
                        state = state,
                        videoHeight = 290.dp,
                        // Strictly pause main-window video whenever MR Stage is active!
                        isPlaybackActive = !state.isInMrStage,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                elevationZ = 5f,
                                cornerRadius = 18.dp,
                                tone = GlassSurfaceTone.STANDARD,
                                customAccent = animatedDishAccent,
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "步骤",
                            style = PicoTheme.typography.labelSmall,
                            color = PicoTheme.colorScheme.labelTertiary,
                        )
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            recipe.steps.forEachIndexed { idx, s ->
                                ToggleableChip(
                                    label = { Text("${idx + 1}. ${s.title.take(6)}") },
                                    isToggleOn = idx == stepIndex,
                                    onClick = { state.jumpToRecipeStep(recipe.id, idx) },
                                )
                            }
                        }
                    }
                }

                // Elevated Dish-Adaptive 3D Crystal Step Card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlassSurface(
                            elevationZ = 14f,
                            cornerRadius = 26.dp,
                            tone = GlassSurfaceTone.ELEVATED,
                            customAccent = animatedDishAccent,
                        )
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val stepProgress = ((stepIndex + 1).toFloat() / recipe.steps.size.coerceAtLeast(1).toFloat())
                        .coerceIn(0f, 1f)
                    val isPassive = step.activityType == StepActivityType.PASSIVE

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .background(
                                    if (isPassive) KitchenColors.SageGlow else animatedDishAccent.copy(alpha = 0.20f),
                                    RoundedCornerShape(999.dp),
                                )
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = if (isPassive) KitchenIcons.TimerClock else KitchenIcons.Flame,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = if (isPassive) KitchenColors.adaptiveSage() else animatedTextAccent,
                            )
                            Text(
                                text = step.heatLevel,
                                style = PicoTheme.typography.labelSmall,
                                color = if (isPassive) KitchenColors.adaptiveSage() else animatedTextAccent,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Text(
                            text = "参考 ${TimeFormat.formatHumanDuration(step.durationSeconds)}",
                            style = PicoTheme.typography.bodySmall,
                            color = PicoTheme.colorScheme.labelTertiary,
                        )
                    }

                    LinearProgressIndicator(
                        progress = { stepProgress },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = step.title,
                        style = PicoTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )

                    Text(
                        text = step.instruction,
                        style = PicoTheme.typography.bodyLargeMultiline,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )

                    // Interactive hand-draggable Slider + steppers + precision wheel timer tray
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                elevationZ = 6f,
                                cornerRadius = 18.dp,
                                tone = GlassSurfaceTone.RECESSED,
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "自由定时",
                                style = PicoTheme.typography.labelMedium,
                                color = PicoTheme.colorScheme.labelSecondary,
                            )
                            Text(
                                text = TimeFormat.formatClock(userTimerSeconds),
                                style = PicoTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = animatedTextAccent,
                            )
                            Button(
                                onClick = { showTimerSheet = true },
                                size = ButtonDefaults.Small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KitchenColors.GlassControlSubtle,
                                    contentColor = PicoTheme.colorScheme.labelPrimary,
                                ),
                            ) {
                                Text("滚轮精调")
                            }
                        }

                        Slider(
                            value = userTimerSeconds.coerceAtMost(1800).toFloat(),
                            onValueChange = { raw ->
                                userTimerSeconds = ((raw / 10f).roundToInt() * 10).coerceIn(10, 1800)
                            },
                            valueRange = 10f..1800f,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                -60 to "-1分",
                                -10 to "-10s",
                                +10 to "+10s",
                                +60 to "+1分",
                            ).forEach { (delta, label) ->
                                Button(
                                    modifier = Modifier.weight(1f),
                                    onClick = { userTimerSeconds = (userTimerSeconds + delta).coerceIn(10, 3600) },
                                    size = ButtonDefaults.Small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KitchenColors.GlassControlFill,
                                        contentColor = PicoTheme.colorScheme.labelPrimary,
                                    ),
                                ) { Text(label) }
                            }
                        }

                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { state.startCurrentStepTimer(durationOverrideSeconds = userTimerSeconds) },
                            size = ButtonDefaults.Regular,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.PearlPrimary,
                                contentColor = KitchenColors.InkDark,
                            ),
                            leadingIcon = {
                                Icon(
                                    painter = KitchenIcons.TimerClock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        ) {
                            Text(
                                text = "开始计时 · ${TimeFormat.formatClock(userTimerSeconds)}",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            modifier = Modifier.weight(1f),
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
                        ) {
                            Text("上一步")
                        }

                        if (isLastStep) {
                            Button(
                                modifier = Modifier.weight(1f),
                                onClick = { state.recordCookingCheckIn() },
                                size = ButtonDefaults.Regular,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KitchenColors.SageCrystal,
                                    contentColor = KitchenColors.InkDark,
                                ),
                                leadingIcon = {
                                    Icon(
                                        painter = KitchenIcons.CheckMark,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            ) {
                                Text("完成出锅", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Button(
                                modifier = Modifier.weight(1f),
                                onClick = { state.moveGuideStep(+1) },
                                size = ButtonDefaults.Regular,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = animatedDishAccent,
                                    contentColor = KitchenColors.InkDark,
                                ),
                                trailingIcon = {
                                    Icon(
                                        painter = KitchenIcons.ChevronRight,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            ) {
                                Text("下一步", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCopilotSheet) {
        AiChefCopilotSheet(
            state = state,
            recipeTitle = recipe.title,
            stepTitle = step.title,
            onClose = { showCopilotSheet = false },
        )
    }

    if (showEquipmentSheet) {
        KitchenEquipmentSheet(
            state = state,
            showRecalibrateAction = true,
            onClose = { showEquipmentSheet = false },
        )
    }

    if (showTimerSheet) {
        CustomTimerPickerSheet(
            initialSeconds = userTimerSeconds,
            title = "设定「${step.title}」计时",
            onDismiss = { showTimerSheet = false },
            onConfirmStart = { pickedSec ->
                userTimerSeconds = pickedSec
                state.startCurrentStepTimer(durationOverrideSeconds = pickedSec)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiChefCopilotSheet(
    state: CookingStateHolder,
    recipeTitle: String,
    stepTitle: String,
    onClose: () -> Unit,
) {
    var copilotInput by remember { mutableStateOf("") }

    Sheet(
        modifier = Modifier.width(560.dp),
        onDismissRequest = onClose,
        title = { Text("AI 烹饪大厨", fontWeight = FontWeight.Bold) },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "《$recipeTitle》 · $stepTitle（${state.equipmentProfile.shortSummary}）",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SampleRecipes.copilotQuickQuestions.forEach { q ->
                    ButtonChip(
                        label = { Text(q) },
                        onClick = { state.askCopilotQuestion(q) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    value = copilotInput,
                    onValueChange = { copilotInput = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("输入问题，如：电磁炉怎么控温防糊？") },
                )
                Button(
                    onClick = {
                        state.askCopilotQuestion(copilotInput)
                        copilotInput = ""
                    },
                    enabled = !state.isCopilotBusy,
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.PearlPrimary,
                        contentColor = KitchenColors.InkDark,
                    ),
                ) {
                    Text(
                        text = if (state.isCopilotBusy) "解答中…" else "提问",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (state.copilotStreamingDraft.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            elevationZ = 6f,
                            cornerRadius = 16.dp,
                            tone = GlassSurfaceTone.ACCENT_ICE,
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "大厨回复中",
                        style = PicoTheme.typography.labelSmall,
                        color = KitchenColors.IceMist,
                    )
                    Text(
                        text = state.copilotStreamingDraft,
                        style = PicoTheme.typography.bodyMediumMultiline,
                    )
                }
            }

            state.copilotHistory.take(3).forEach { turn ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            elevationZ = 4f,
                            cornerRadius = 16.dp,
                            tone = GlassSurfaceTone.RECESSED,
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = turn.question,
                        style = PicoTheme.typography.labelMedium,
                        color = KitchenColors.ChampagneAccent,
                    )
                    Text(
                        text = turn.answer,
                        style = PicoTheme.typography.bodyMediumMultiline,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                }
            }
        }
    }
}
