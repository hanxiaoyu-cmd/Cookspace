package com.pico.cookassistant.content

import android.app.Activity
import android.content.pm.PackageManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.ui.CookingSession
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.MainNavTab
import com.pico.cookassistant.ui.SideWingMode
import com.pico.cookassistant.ui.components.KitchenSideWingCabin
import com.pico.cookassistant.ui.screens.CookingGuideScreen
import com.pico.cookassistant.ui.screens.PrepChecklistScreen
import com.pico.cookassistant.ui.screens.RecipeHubScreen
import com.pico.cookassistant.ui.screens.SettingsScreen
import com.pico.cookassistant.ui.screens.TimersScreen
import com.pico.cookassistant.ui.theme.DishThemeExtractor
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.NumberBadge
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.ToggleIconButton
import com.pico.spatial.ui.design.ToggleIconButtonDefaults
import com.pico.spatial.ui.design.windows.AlertDialog
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.windows.SubwindowPlacement
import com.pico.spatial.ui.design.windows.TabBar
import com.pico.spatial.ui.design.windows.Toolbar
import com.pico.spatial.ui.design.windows.ToolbarDefaults
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.platform.ability.UpperLimbRenderMode
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.WindowContainerScope
import kotlinx.coroutines.launch

const val MAIN_WINDOW_CONTAINER_ID = "CookAssistantMainWindow"
const val KITCHEN_MR_STAGE_ID = "KitchenMRStage"
private const val SPATIAL_DATA_PERMISSION = "com.picovr.permission.SPATIAL_DATA"
private const val REQ_CODE_MR = 2002

@Composable
fun WindowContainerScope.HomePage() {
    val context = LocalContext.current
    val state = CookingSession.getOrCreate(context)
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()

    // Smooth dish-adaptive ambient frosted glass tint driven by the active dish's real color
    val activePalette = DishThemeExtractor.paletteFor(state.activeGuideRecipe)
    val targetWash = if (state.activeGuideRecipe != null) {
        activePalette.ambientWash
    } else {
        Color.Transparent
    }
    val animatedAmbientWash by animateColorAsState(
        targetValue = targetWash,
        animationSpec = tween(durationMillis = 650),
        label = "DishAmbientGlassWash",
    )

    val openKitchenMrStage: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, SPATIAL_DATA_PERMISSION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            (context as? Activity)?.let { act ->
                ActivityCompat.requestPermissions(act, arrayOf(SPATIAL_DATA_PERMISSION), REQ_CODE_MR)
            }
        }
        // Automatically ensure an active dish when entering MR with an empty menu
        state.ensureActiveRecipeForMr()
        // Pause main window playback IMMEDIATELY before opening Stage so zero double audio ever occurs
        state.isInMrStage = true
        state.isSideWingExpanded = false
        scope.launch {
            val result = navigator.openStage(
                KITCHEN_MR_STAGE_ID,
                style = StageStyle.Mixed,
                upperLimbRenderMode = UpperLimbRenderMode.Visible,
            )
            if (result is OpenStageResult.Allowed) {
                runCatching { navigator.minimizeWindowContainer() }
            } else {
                state.isInMrStage = false
            }
        }
    }

    // 1. Floating external spatial TabBar
    KitchenFloatingTabBar(state = state)

    // 2. Right-wing 14° Y-axis inward-tilted Subwindow (Floating Today Menu Checklist + Interactive Timer)
    if (state.isSideWingExpanded && !state.isInMrStage) {
        Subwindow(
            placement = SubwindowPlacement.Right,
            offset = DpOffset3D(26.dp, 0.dp, 0.dp),
            rotation3D = Rotation3D(-14f, RotationAxis3D.Y),
        ) {
            KitchenSideWingCabin(
                state = state,
                onClose = { state.isSideWingExpanded = false },
            )
        }
    }

    // 3. Bottom floating hand-gesture Toolbar
    KitchenBottomToolbar(
        state = state,
        onEnterMrStage = openKitchenMrStage,
    )

    // Main native PICO OS 6 3D frosted-glass window (single unified glass body, zero duplicate outer frame)
    Box(
        modifier = Modifier
            .windowConstraints(
                minWidth = 860.dp,
                minHeight = 560.dp,
                maxWidth = 1440.dp,
                maxHeight = 960.dp,
            )
            .fillMaxSize()
            .drawBehind {
                // Whisper-subtle volumetric dish-adaptive ambient refraction wash across the native window glass
                if (animatedAmbientWash.alpha > 0.005f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedAmbientWash,
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.22f, size.height * 0.12f),
                            radius = size.maxDimension * 0.82f,
                        ),
                    )
                }
            },
    ) {
        when (MainNavTab.entries[state.selectedTabIndex]) {
            MainNavTab.RECIPES -> RecipeHubScreen(state = state)
            MainNavTab.PREP -> PrepChecklistScreen(state = state)
            MainNavTab.GUIDE -> CookingGuideScreen(
                state = state,
                onEnterMrWorkspace = openKitchenMrStage,
            )
            MainNavTab.TIMELINE -> TimersScreen(state = state)
            MainNavTab.SETTINGS -> SettingsScreen(state = state)
        }

        if (state.statusBannerMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp),
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 540.dp)
                        .liquidGlassSurface(
                            elevationZ = 24f,
                            cornerRadius = 999.dp,
                            tone = GlassSurfaceTone.ELEVATED,
                            interactiveHover = true,
                        )
                        .clickable { state.dismissToast() }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.statusBannerMessage,
                        style = PicoTheme.typography.bodySmall,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                    Icon(
                        painter = KitchenIcons.CloseCross,
                        contentDescription = "关闭提示",
                        modifier = Modifier.size(14.dp),
                        tint = PicoTheme.colorScheme.labelSecondary,
                    )
                }
            }
        }
    }

    val alertEvent = state.activeAlertDialogEvent
    if (alertEvent != null) {
        AlertDialog(
            onDismissRequest = { state.acknowledgeTimerAlarm(alertEvent.timerId) },
            title = {
                Text(
                    text = if (alertEvent.isOvertimeRepeat) {
                        "已超时 ${TimeFormat.formatClock(-alertEvent.overtimeSeconds)} · 注意火候"
                    } else {
                        "计时到点"
                    },
                    color = KitchenColors.RoseAlert,
                    fontWeight = FontWeight.Bold,
                )
            },
            content = {
                Text(
                    text = "「${alertEvent.label}」时间已到，请及时查看锅内火候。",
                    style = PicoTheme.typography.bodyMediumMultiline,
                )
            },
            buttons = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = { state.addMinuteToTimer(alertEvent.timerId) },
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PicoTheme.colorScheme.fillSecondary,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) {
                        Text("再延 1 分钟")
                    }
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = { state.acknowledgeTimerAlarm(alertEvent.timerId) },
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) {
                        Text("我知道了", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
        )
    }
}

@Composable
private fun KitchenFloatingTabBar(state: CookingStateHolder) {
    val icons = listOf(
        KitchenIcons.RecipeBook,
        KitchenIcons.Checklist,
        KitchenIcons.ChefPot,
        KitchenIcons.TimerClock,
        KitchenIcons.SettingsGear,
    )
    val badgeCount = state.activeTimerCountBadge
    TabBar {
        MainNavTab.entries.forEachIndexed { idx, tab ->
            item(
                selected = state.selectedTabIndex == idx,
                onClick = { state.selectedTabIndex = idx },
                mainContent = {
                    Icon(
                        painter = icons[idx],
                        contentDescription = tab.title,
                        modifier = Modifier.size(22.dp),
                    )
                },
                badge = if (tab == MainNavTab.TIMELINE && badgeCount > 0) {
                    { NumberBadge(number = badgeCount) }
                } else {
                    null
                },
                supportContent = { Text(tab.title) },
            )
        }
    }
}

@Composable
private fun KitchenBottomToolbar(
    state: CookingStateHolder,
    onEnterMrStage: () -> Unit,
) {
    val transparentBtnColors = ButtonDefaults.buttonColors(
        containerColor = Color.Transparent,
        contentColor = PicoTheme.colorScheme.labelPrimary,
    )
    val activeWingBtnColors = ButtonDefaults.buttonColors(
        containerColor = KitchenColors.GlassControlFill,
        contentColor = PicoTheme.colorScheme.labelPrimary,
    )
    val toggleColors = ToggleIconButtonDefaults.toggleIconButtonColors(
        uncheckedContainerColor = Color.Transparent,
        uncheckedContentColor = PicoTheme.colorScheme.labelSecondary,
        checkedContainerColor = KitchenColors.GlassControlFill,
        checkedContentColor = PicoTheme.colorScheme.labelPrimary,
    )

    val sideWingActive = state.isSideWingExpanded

    Toolbar(
        contentConfiguration = ToolbarDefaults.contentConfiguration(),
        supportingConfiguration = ToolbarDefaults.supportingConfiguration(
            backgroundColor = KitchenColors.PearlPrimary,
        ),
        supportingContent = {
            Button(
                onClick = onEnterMrStage,
                size = ButtonDefaults.Regular,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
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
    ) {
        Button(
            onClick = {
                if (sideWingActive) {
                    state.isSideWingExpanded = false
                } else {
                    state.sideWingMode = SideWingMode.MENU
                    state.isSideWingExpanded = true
                }
            },
            size = ButtonDefaults.Regular,
            colors = if (sideWingActive) activeWingBtnColors else transparentBtnColors,
            leadingIcon = {
                Icon(
                    painter = KitchenIcons.MenuList,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
        ) {
            val count = state.selectedRecipes.size
            Text(if (count > 0) "今日清单 ($count)" else "今日清单")
        }

        ToggleIconButton(
            checked = state.isSoundAlertEnabled,
            onCheckedChange = { state.toggleSoundEnabled(it) },
            size = ToggleIconButtonDefaults.Regular,
            colors = toggleColors,
        ) {
            Icon(
                painter = KitchenIcons.SoundWave,
                contentDescription = if (state.isSoundAlertEnabled) "提示音已开启" else "提示音已静音",
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
