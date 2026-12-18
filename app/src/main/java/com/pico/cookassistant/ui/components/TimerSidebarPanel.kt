package com.pico.cookassistant.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.timer.KitchenTimerItem
import com.pico.cookassistant.domain.timer.TimerRiskStatus
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.theme.DishThemeExtractor
import com.pico.cookassistant.ui.theme.EnableWideGamutWindow
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.KitchenRadii
import com.pico.cookassistant.ui.theme.liquidGlassSurface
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
import com.pico.spatial.ui.design.Timepicker
import com.pico.spatial.ui.design.TimepickerConfig
import com.pico.spatial.ui.design.TimepickerElement
import com.pico.spatial.ui.design.TitleAlignment
import com.pico.spatial.ui.design.TitleBar
import com.pico.spatial.ui.design.ToggleIconButton
import com.pico.spatial.ui.design.ToggleIconButtonDefaults
import com.pico.spatial.ui.design.ToggleableChip
import com.pico.spatial.ui.design.windows.Sheet
import kotlin.math.roundToInt

/**
 * Interactive hand-gesture custom timer composer with culinary presets & pot zone tags.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveTimerComposer(
    selectedSeconds: Int,
    onSecondsChange: (Int) -> Unit,
    onStartTimer: (seconds: Int, label: String, zoneLabel: String) -> Unit,
    compact: Boolean = false,
    accentColor: Color = KitchenColors.adaptiveChampagne(),
) {
    val taskPresets = listOf("通用计时", "腌制", "焯水", "焖炖", "蒸制", "收汁")
    var selectedTaskIdx by remember { mutableIntStateOf(0) }
    val clampedSec = selectedSeconds.coerceIn(10, 3600)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                cornerRadius = KitchenRadii.Card,
                tone = GlassSurfaceTone.ELEVATED,
                customAccent = accentColor,
            )
            .padding(if (compact) 16.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
                    tint = accentColor,
                )
                Text(
                    text = "新建计时",
                    style = PicoTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = TimeFormat.formatClock(clampedSec),
                style = if (compact) PicoTheme.typography.headlineMedium else PicoTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = accentColor,
            )
        }

        Slider(
            value = clampedSec.coerceAtMost(1800).toFloat(),
            onValueChange = { raw ->
                val snapped = ((raw / 10f).roundToInt() * 10).coerceIn(10, 1800)
                onSecondsChange(snapped)
            },
            valueRange = 10f..1800f,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                -60 to "-1分",
                -10 to "-10s",
                +10 to "+10s",
                +60 to "+1分",
            ).forEach { (delta, label) ->
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { onSecondsChange((clampedSec + delta).coerceIn(10, 3600)) },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) {
                    Text(label)
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                60 to "1分",
                180 to "3分",
                300 to "5分",
                480 to "8分",
                600 to "10分",
                900 to "15分",
            ).forEach { (sec, label) ->
                ButtonChip(
                    label = { Text(label) },
                    onClick = { onSecondsChange(sec) },
                )
            }
        }

        if (!compact) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                taskPresets.forEachIndexed { idx, tag ->
                    ToggleableChip(
                        label = { Text(tag) },
                        isToggleOn = selectedTaskIdx == idx,
                        onClick = { selectedTaskIdx = idx },
                    )
                }
            }
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val chosenTask = taskPresets[selectedTaskIdx]
                val timerLabel = if (chosenTask == "通用计时") "计时器" else chosenTask
                onStartTimer(clampedSec, timerLabel, chosenTask)
            },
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
                text = "开始计时 · ${TimeFormat.formatClock(clampedSec)}",
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Spatial glass Sheet with native PICO Timepicker wheels (Minutes + Seconds).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomTimerPickerSheet(
    initialSeconds: Int,
    title: String = "自由设定计时时长",
    onDismiss: () -> Unit,
    onConfirmStart: (Int) -> Unit,
) {
    var minutes by remember(initialSeconds) { mutableIntStateOf((initialSeconds / 60).coerceIn(0, 59)) }
    var seconds by remember(initialSeconds) { mutableIntStateOf((initialSeconds % 60).coerceIn(0, 59)) }
    val totalSec = (minutes * 60 + seconds).coerceAtLeast(10)

    Sheet(
        modifier = Modifier.width(480.dp),
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        bottom = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                Button(
                    onClick = onDismiss,
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) {
                    Text("取消")
                }
                Button(
                    onClick = {
                        onConfirmStart(totalSec)
                        onDismiss()
                    },
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.PearlPrimary,
                        contentColor = KitchenColors.InkDark,
                    ),
                ) {
                    Text("开始计时 · ${TimeFormat.formatClock(totalSec)}", fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "分钟",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = PicoTheme.typography.labelMedium,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
                Text(
                    text = "秒钟",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = PicoTheme.typography.labelMedium,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            }

            Timepicker(
                config = TimepickerConfig.create(
                    minute = TimepickerElement.minutes("分"),
                    second = TimepickerElement.seconds("秒"),
                    rowNumber = 3,
                ),
                onMinutesChanged = { minutes = it },
                onSecondsChanged = { seconds = it },
                gap = 16.dp,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    30 to "30秒",
                    60 to "1分钟",
                    180 to "3分钟",
                    300 to "5分钟",
                    480 to "8分钟",
                    600 to "10分钟",
                ).forEach { (presetSec, label) ->
                    ButtonChip(
                        label = { Text(label) },
                        onClick = {
                            onConfirmStart(presetSec)
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Right-wing 14° Y-axis inward-tilted Subwindow:
 * Clean, single-purpose interactive kitchen timer tool sidebar.
 */
@Composable
fun KitchenSideWingCabin(
    state: CookingStateHolder,
    onClose: () -> Unit,
) {
    EnableWideGamutWindow()
    val dishPalette = DishThemeExtractor.paletteFor(state.activeGuideRecipe)

    Column(modifier = Modifier.fillMaxSize()) {
        TitleBar(
            modifier = Modifier.fillMaxWidth(),
            titleAlignment = TitleAlignment.Center,
            title = {
                Text(
                    text = "计时器",
                    fontWeight = FontWeight.Bold,
                )
            },
            leadingActions = {
                IconButton(
                    onClick = onClose,
                    size = IconButtonDefaults.Small,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) {
                    Icon(
                        painter = KitchenIcons.CloseCross,
                        contentDescription = "收起计时器",
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
            trailingActions = {
                ToggleIconButton(
                    checked = state.isSoundAlertEnabled,
                    onCheckedChange = { state.toggleSoundEnabled(it) },
                    size = ToggleIconButtonDefaults.Small,
                    colors = ToggleIconButtonDefaults.toggleIconButtonColors(
                        uncheckedContainerColor = Color.Transparent,
                        uncheckedContentColor = PicoTheme.colorScheme.labelSecondary,
                        checkedContainerColor = KitchenColors.GlassControlFill,
                        checkedContentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) {
                    Icon(
                        painter = KitchenIcons.SoundWave,
                        contentDescription = if (state.isSoundAlertEnabled) "提示音已开启" else "提示音已静音",
                        modifier = Modifier.size(16.dp),
                    )
                }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            InteractiveTimerComposer(
                selectedSeconds = state.customTimerDraftSeconds,
                onSecondsChange = { state.customTimerDraftSeconds = it },
                onStartTimer = { sec, label, zone ->
                    state.startNamedTimer(label, sec, potZoneLabel = zone)
                },
                compact = true,
                accentColor = dishPalette.adaptiveTextColor(),
            )

            if (state.activeTimers.isNotEmpty()) {
                Text(
                    text = "进行中（${state.activeTimers.size}）",
                    style = PicoTheme.typography.labelLarge,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
                state.activeTimers.forEach { timer ->
                    SpatialTimerDialCard(timer = timer, state = state)
                }
            }
        }
    }
}

@Composable
fun SpatialTimerDialCard(
    timer: KitchenTimerItem,
    state: CookingStateHolder,
) {
    val (tone, accent, statusLabel) = when {
        timer.isRinging -> Triple(GlassSurfaceTone.ACCENT_ROSE, KitchenColors.adaptiveRose(), "到点响铃")
        timer.status == TimerRiskStatus.OVERTIME -> Triple(GlassSurfaceTone.ACCENT_ROSE, KitchenColors.adaptiveRose(), "已超时")
        timer.isWarningSoon -> Triple(GlassSurfaceTone.ACCENT_WARM, KitchenColors.adaptiveAmber(), "即将完成")
        timer.status == TimerRiskStatus.PAUSED -> Triple(GlassSurfaceTone.RECESSED, PicoTheme.colorScheme.labelSecondary, "已暂停")
        else -> Triple(GlassSurfaceTone.ACCENT_SAGE, KitchenColors.adaptiveSage(), timer.potZoneLabel)
    }

    val zLayer = if (timer.isRinging) 14f else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                elevationZ = zLayer,
                cornerRadius = KitchenRadii.Card,
                tone = tone,
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = statusLabel,
                    style = PicoTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = timer.label,
                    style = PicoTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SymbolicCircularProgressIndicator(
                    progress = { timer.progressFraction },
                    progressSymbol = {
                        Text(
                            text = "${(timer.progressFraction * 100).toInt()}%",
                            style = PicoTheme.typography.bodyTiny,
                        )
                    },
                )
                Text(
                    text = TimeFormat.formatClock(timer.remainingSeconds),
                    style = PicoTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (timer.isRinging) accent else PicoTheme.colorScheme.labelPrimary,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (timer.isRinging) {
                Button(
                    modifier = Modifier.weight(1.2f),
                    onClick = { state.acknowledgeTimerAlarm(timer.id) },
                    size = ButtonDefaults.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.PearlPrimary,
                        contentColor = KitchenColors.InkDark,
                    ),
                ) {
                    Text("停响", fontWeight = FontWeight.SemiBold)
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
                ) {
                    Text(if (timer.status == TimerRiskStatus.PAUSED) "继续" else "暂停")
                }
            }

            Button(
                modifier = Modifier.weight(0.85f),
                onClick = { state.adjustTimerSeconds(timer.id, -30) },
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.GlassControlSubtle,
                    contentColor = PicoTheme.colorScheme.labelPrimary,
                ),
            ) {
                Text("-30s")
            }

            Button(
                modifier = Modifier.weight(0.85f),
                onClick = { state.adjustTimerSeconds(timer.id, +60) },
                size = ButtonDefaults.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = KitchenColors.GlassControlFill,
                    contentColor = PicoTheme.colorScheme.labelPrimary,
                ),
            ) {
                Text("+1分")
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
                    painter = KitchenIcons.TrashBin,
                    contentDescription = "删除计时器",
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
