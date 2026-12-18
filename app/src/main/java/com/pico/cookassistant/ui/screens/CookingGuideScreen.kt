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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.data.local.SampleRecipes
import com.pico.cookassistant.domain.StepIngredientMatcher
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.model.StepActivityType
import com.pico.cookassistant.domain.scheduler.CookingScheduler
import com.pico.cookassistant.domain.timer.TimerRiskStatus
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.MainNavTab
import com.pico.cookassistant.ui.components.CustomTimerPickerSheet
import com.pico.cookassistant.ui.components.KitchenMrEntryButton
import com.pico.cookassistant.ui.components.KitchenPrepSidebarButton
import com.pico.cookassistant.ui.components.KitchenTimerSidebarButton
import com.pico.cookassistant.ui.components.StepVisualCard
import com.pico.cookassistant.ui.theme.DishThemeExtractor
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.KitchenRadii
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonChip
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.LinearProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.SymbolicCircularProgressIndicator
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
                leadingGap = 12.dp,
                trailingGap = 8.dp,
                leadingActions = { KitchenPrepSidebarButton(state = state) },
                title = {
                    Text(
                        text = "跟做",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingActions = {
                    KitchenTimerSidebarButton(state = state)
                    KitchenMrEntryButton(onEnterMrWorkspace = onEnterMrWorkspace)
                },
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
                        .width(460.dp)
                        .liquidGlassSurface(
                            cornerRadius = KitchenRadii.Card,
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
                        text = "先去「菜谱库」挑选一道想做的菜，或搜索导入 B站 / 图文教程即可开始空间跟做。",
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
                        Text("去菜谱库挑菜", fontWeight = FontWeight.SemiBold)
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
        animationSpec = tween(durationMillis = 550),
        label = "GuideDishAccent",
    )
    val animatedTextAccent by animateColorAsState(
        targetValue = dishPalette.adaptiveTextColor(),
        animationSpec = tween(durationMillis = 550),
        label = "GuideTextAccent",
    )

    var userTimerSeconds by remember(recipe.id, stepIndex, step.durationSeconds) {
        mutableIntStateOf(step.durationSeconds.coerceIn(10, 1800))
    }
    val stepIngredients = remember(recipe.id, stepIndex) {
        StepIngredientMatcher.matchForStep(recipe, step)
    }
    val existingStepTimer = state.findTimerForStep(recipe.id, step.index)

    Column(modifier = Modifier.fillMaxSize()) {
        TitleBar(
            modifier = Modifier.fillMaxWidth(),
            titleAlignment = TitleAlignment.Center,
            leadingGap = 12.dp,
            trailingGap = 8.dp,
            leadingActions = { KitchenPrepSidebarButton(state = state) },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = recipe.title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "第 ${stepIndex + 1}/${recipe.steps.size} 步 · 预计还剩 ${TimeFormat.formatHumanDuration(remSec)}",
                        style = PicoTheme.typography.bodySmall,
                        color = animatedTextAccent,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            trailingActions = {
                Button(
                    onClick = { showEquipmentSheet = true },
                    size = ButtonDefaults.Small,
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
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                    leadingIcon = {
                        Icon(
                            painter = KitchenIcons.SparkleAi,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                ) {
                    Text("AI 大厨")
                }
                KitchenTimerSidebarButton(state = state)
                KitchenMrEntryButton(onEnterMrWorkspace = onEnterMrWorkspace)
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 32.dp, end = 32.dp, top = 0.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isRecalibratingTiming) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            cornerRadius = KitchenRadii.Inner,
                            tone = GlassSurfaceTone.ACCENT_ICE,
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "AI 正在结合「${state.equipmentProfile.shortSummary}」重算参考时长…",
                        style = PicoTheme.typography.bodyMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // Left Media & Step Navigation Column
                Column(
                    modifier = Modifier.weight(1.05f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    StepVisualCard(
                        recipe = recipe,
                        step = step,
                        state = state,
                        videoHeight = 256.dp,
                        isPlaybackActive = !state.isInMrStage && !state.isCookingSessionPaused,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                cornerRadius = KitchenRadii.Inner,
                                tone = GlassSurfaceTone.STANDARD,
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

                // Right Primary Step Focus Card (compact, high-clarity, always reachable CTA)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlassSurface(
                            elevationZ = 8f,
                            cornerRadius = KitchenRadii.Panel,
                            tone = GlassSurfaceTone.ELEVATED,
                            customAccent = animatedDishAccent,
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(
                                        if (isPassive) KitchenColors.SageGlow else KitchenColors.ChampagneSoft,
                                        RoundedCornerShape(KitchenRadii.Pill),
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = if (isPassive) KitchenIcons.TimerClock else KitchenIcons.Flame,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (isPassive) KitchenColors.adaptiveSage() else KitchenColors.adaptiveAmber(),
                                )
                                Text(
                                    text = step.heatLevel,
                                    style = PicoTheme.typography.labelSmall,
                                    color = if (isPassive) KitchenColors.adaptiveSage() else KitchenColors.adaptiveAmber(),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(
                                text = if (isPassive) "焖煮等待" else "灶前操作",
                                style = PicoTheme.typography.bodyTiny,
                                color = PicoTheme.colorScheme.labelSecondary,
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

                    // Inline Step Ingredient & Dosage Strip
                    if (stepIngredients.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            stepIngredients.forEach { ing ->
                                Row(
                                    modifier = Modifier
                                        .background(
                                            KitchenColors.GlassControlSubtle,
                                            RoundedCornerShape(KitchenRadii.Pill),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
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
                                        color = animatedTextAccent,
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

                    // Safety & Technique Callout
                    if (step.safetyTip.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    KitchenColors.ChampagneSoft,
                                    RoundedCornerShape(KitchenRadii.Inner),
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = KitchenIcons.ShieldAlert,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = KitchenColors.adaptiveAmber(),
                            )
                            Text(
                                text = step.safetyTip,
                                style = PicoTheme.typography.bodySmall,
                                color = PicoTheme.colorScheme.labelPrimary,
                            )
                        }
                    }

                    // Step Timer Module (spacious interactive slider or live dial)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                cornerRadius = KitchenRadii.Inner,
                                tone = GlassSurfaceTone.RECESSED,
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (existingStepTimer != null) {
                            val timerAccent = when {
                                existingStepTimer.isRinging || existingStepTimer.status == TimerRiskStatus.OVERTIME -> KitchenColors.adaptiveRose()
                                existingStepTimer.isWarningSoon -> KitchenColors.adaptiveAmber()
                                else -> KitchenColors.adaptiveSage()
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SymbolicCircularProgressIndicator(
                                        progress = { existingStepTimer.progressFraction },
                                        progressSymbol = {
                                            Text(
                                                text = "${(existingStepTimer.progressFraction * 100).toInt()}%",
                                                style = PicoTheme.typography.bodyTiny,
                                            )
                                        },
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = TimeFormat.formatClock(existingStepTimer.remainingSeconds),
                                            style = PicoTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = timerAccent,
                                        )
                                        Text(
                                            text = existingStepTimer.label,
                                            style = PicoTheme.typography.bodySmall,
                                            color = PicoTheme.colorScheme.labelSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (existingStepTimer.isRinging) {
                                        Button(
                                            onClick = { state.acknowledgeTimerAlarm(existingStepTimer.id) },
                                            size = ButtonDefaults.Small,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = KitchenColors.PearlPrimary,
                                                contentColor = KitchenColors.InkDark,
                                            ),
                                        ) { Text("我知道了", fontWeight = FontWeight.SemiBold) }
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
                                    IconButton(
                                        onClick = { state.removeTimer(existingStepTimer.id) },
                                        size = IconButtonDefaults.Small,
                                        colors = IconButtonDefaults.iconButtonColors(
                                            containerColor = KitchenColors.GlassControlSubtle,
                                            contentColor = PicoTheme.colorScheme.labelSecondary,
                                        ),
                                    ) {
                                        Icon(
                                            painter = KitchenIcons.TrashBin,
                                            contentDescription = "移除计时器",
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painter = KitchenIcons.TimerClock,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = animatedTextAccent,
                                    )
                                    Text(
                                        text = "自由定时",
                                        style = PicoTheme.typography.labelMedium,
                                        color = PicoTheme.colorScheme.labelSecondary,
                                    )
                                }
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
                                value = userTimerSeconds.coerceIn(10, 1800).toFloat(),
                                onValueChange = { raw ->
                                    userTimerSeconds = ((raw / 10f).roundToInt() * 10).coerceIn(10, 1800)
                                },
                                valueRange = 10f..1800f,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    onClick = { userTimerSeconds = (userTimerSeconds - 30).coerceAtLeast(10) },
                                    size = ButtonDefaults.Small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KitchenColors.GlassControlSubtle,
                                        contentColor = PicoTheme.colorScheme.labelPrimary,
                                    ),
                                ) { Text("-30s") }
                                Button(
                                    onClick = { userTimerSeconds = (userTimerSeconds + 30).coerceAtMost(3600) },
                                    size = ButtonDefaults.Small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KitchenColors.GlassControlSubtle,
                                        contentColor = PicoTheme.colorScheme.labelPrimary,
                                    ),
                                ) { Text("+30s") }
                                Button(
                                    onClick = { userTimerSeconds = 180 },
                                    size = ButtonDefaults.Small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KitchenColors.GlassControlSubtle,
                                        contentColor = PicoTheme.colorScheme.labelPrimary,
                                    ),
                                ) { Text("3分") }
                                Button(
                                    onClick = { userTimerSeconds = 300 },
                                    size = ButtonDefaults.Small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KitchenColors.GlassControlSubtle,
                                        contentColor = PicoTheme.colorScheme.labelPrimary,
                                    ),
                                ) { Text("5分") }
                                Button(
                                    modifier = Modifier.weight(1f),
                                    onClick = { state.startCurrentStepTimer(durationOverrideSeconds = userTimerSeconds) },
                                    size = ButtonDefaults.Small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KitchenColors.PearlPrimary,
                                        contentColor = KitchenColors.InkDark,
                                    ),
                                ) {
                                    Text("启动计时", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Primary Navigation & Pause Footer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            modifier = Modifier.weight(0.95f),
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

                        Button(
                            modifier = Modifier.weight(0.75f),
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
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        ) {
                            Text("暂离")
                        }

                        if (isLastStep) {
                            Button(
                                modifier = Modifier.weight(1.25f),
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
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            ) {
                                Text("完成出锅", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Button(
                                modifier = Modifier.weight(1.25f),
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
                            cornerRadius = KitchenRadii.Inner,
                            tone = GlassSurfaceTone.ACCENT_ICE,
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "大厨回复中",
                        style = PicoTheme.typography.labelSmall,
                        color = KitchenColors.adaptiveIce(),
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
                            cornerRadius = KitchenRadii.Inner,
                            tone = GlassSurfaceTone.RECESSED,
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = turn.question,
                        style = PicoTheme.typography.labelMedium,
                        color = KitchenColors.adaptiveChampagne(),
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
