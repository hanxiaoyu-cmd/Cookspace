package com.pico.cookassistant.content

import android.app.Activity
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.ui.CookingSession
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.MainNavTab
import com.pico.cookassistant.ui.components.AppOnboardingSheet
import com.pico.cookassistant.ui.components.CookingCompletionOverlayCard
import com.pico.cookassistant.ui.components.CookingPausedOverlayCard
import com.pico.cookassistant.ui.components.KitchenSideWingCabin
import com.pico.cookassistant.ui.screens.CookingGuideScreen
import com.pico.cookassistant.ui.screens.KitchenPrepWingCabin
import com.pico.cookassistant.ui.screens.RecipeHubScreen
import com.pico.cookassistant.ui.screens.SettingsScreen
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.KitchenRadii
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.NumberBadge
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.AlertDialog
import com.pico.spatial.ui.design.windows.Sheet
import com.pico.spatial.ui.design.windows.Subwindow
import com.pico.spatial.ui.design.windows.SubwindowPlacement
import com.pico.spatial.ui.design.windows.TabBar
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.foundation.layout.zOffset
import com.pico.spatial.ui.platform.ability.UpperLimbRenderMode
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.WindowContainerScope
import kotlinx.coroutines.delay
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

    val openKitchenMrStage: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, SPATIAL_DATA_PERMISSION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            (context as? Activity)?.let { act ->
                ActivityCompat.requestPermissions(act, arrayOf(SPATIAL_DATA_PERMISSION), REQ_CODE_MR)
            }
        }
        state.ensureActiveRecipeForMr()
        state.isAppOnboardingVisible = false
        state.isInMrStage = true
        state.isSideWingExpanded = false
        state.isPrepWingExpanded = false
        scope.launch {
            val result = navigator.openStage(
                KITCHEN_MR_STAGE_ID,
                style = StageStyle.Mixed,
                upperLimbRenderMode = UpperLimbRenderMode.Visible,
            )
            if (result is OpenStageResult.Allowed) {
                for (attempt in 0 until 25) {
                    if (!state.isInMrStage) break
                    val minimized = runCatching { navigator.minimizeWindowContainer() }.getOrDefault(false)
                    if (minimized) break
                    delay(80L)
                }
            } else {
                state.isInMrStage = false
            }
        }
    }

    // 1. Floating external spatial TabBar (4 destinations)
    KitchenFloatingTabBar(state = state)

    // 2A. Left-wing 14° Y-axis inward-tilted Subwindow (Detached Ingredient Checklist Sidebar)
    if (state.isPrepWingExpanded && !state.isInMrStage) {
        Subwindow(
            placement = SubwindowPlacement.Left,
            offset = DpOffset3D(-28.dp, 0.dp, 0.dp),
            rotation3D = Rotation3D(14f, RotationAxis3D.Y),
        ) {
            KitchenPrepWingCabin(
                state = state,
                onClose = { state.isPrepWingExpanded = false },
            )
        }
    }

    // 2B. Right-wing 14° Y-axis inward-tilted Subwindow (Floating Interactive Timer)
    if (state.isSideWingExpanded && !state.isInMrStage) {
        Subwindow(
            placement = SubwindowPlacement.Right,
            offset = DpOffset3D(28.dp, 0.dp, 0.dp),
            rotation3D = Rotation3D(-14f, RotationAxis3D.Y),
        ) {
            KitchenSideWingCabin(
                state = state,
                onClose = { state.isSideWingExpanded = false },
            )
        }
    }

    // Main native PICO OS 6 3D frosted-glass window (clean system material, zero redundant overlays)
    Box(
        modifier = Modifier
            .windowConstraints(
                minWidth = 920.dp,
                minHeight = 560.dp,
                maxWidth = 1360.dp,
                maxHeight = 840.dp,
            )
            .fillMaxSize(),
    ) {
        when (MainNavTab.entries[state.selectedTabIndex.coerceIn(0, MainNavTab.entries.lastIndex)]) {
            MainNavTab.RECIPES -> RecipeHubScreen(
                state = state,
                onEnterMrWorkspace = openKitchenMrStage,
            )
            MainNavTab.GUIDE -> CookingGuideScreen(
                state = state,
                onEnterMrWorkspace = openKitchenMrStage,
            )
            MainNavTab.SETTINGS -> SettingsScreen(
                state = state,
                onEnterMrWorkspace = openKitchenMrStage,
            )
        }

        if (state.statusBannerMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
                    .zOffset { 16f },
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 580.dp)
                        .liquidGlassSurface(
                            elevationZ = 14f,
                            cornerRadius = KitchenRadii.Pill,
                            tone = GlassSurfaceTone.ELEVATED,
                        )
                        .padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.statusBannerMessage,
                        style = PicoTheme.typography.bodySmall,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                    val undoLabel = state.toastUndoLabel
                    if (undoLabel != null && state.toastUndoAction != null) {
                        Button(
                            onClick = { state.triggerToastUndo() },
                            size = ButtonDefaults.Small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.PearlPrimary,
                                contentColor = KitchenColors.InkDark,
                            ),
                            leadingIcon = {
                                Icon(
                                    painter = KitchenIcons.UndoArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                )
                            },
                        ) {
                            Text(undoLabel, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Icon(
                        painter = KitchenIcons.CloseCross,
                        contentDescription = "关闭提示",
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { state.dismissToast() },
                        tint = PicoTheme.colorScheme.labelSecondary,
                    )
                }
            }
        }
    }

    // First-launch Whole-App Onboarding Guide (skippable)
    if (state.isAppOnboardingVisible && !state.isInMrStage) {
        AppOnboardingSheet(
            onDismissOrSkip = { state.completeAppOnboarding() },
            onEnterMrWorkspace = {
                state.completeAppOnboarding()
                openKitchenMrStage()
            },
        )
    }

    // Global Cooking Pause Sheet
    if (state.isCookingSessionPaused && !state.isInMrStage) {
        Sheet(
            modifier = Modifier.width(520.dp),
            onDismissRequest = { state.resumeCookingSession() },
            title = { Text("暂停烹饪", fontWeight = FontWeight.Bold) },
        ) {
            CookingPausedOverlayCard(
                state = state,
                inMrStage = false,
                onExitAction = { state.exitCookingToRecipes() },
            )
        }
    }

    // Cooking Completion Summary Sheet
    val completedRecord = state.completedSummaryRecord
    if (completedRecord != null && !state.isInMrStage) {
        Sheet(
            modifier = Modifier.width(560.dp),
            onDismissRequest = { state.dismissCompletedSummary() },
            title = { Text("烹饪完成", fontWeight = FontWeight.Bold) },
        ) {
            CookingCompletionOverlayCard(
                record = completedRecord,
                state = state,
                inMrStage = false,
            )
        }
    }

    // Timer Ringing AlertDialog
    val alertEvent = state.activeAlertDialogEvent
    if (alertEvent != null && !state.isInMrStage) {
        AlertDialog(
            onDismissRequest = { state.acknowledgeTimerAlarm(alertEvent.timerId) },
            title = {
                Text(
                    text = if (alertEvent.isOvertimeRepeat) {
                        "已超时 ${TimeFormat.formatClock(-alertEvent.overtimeSeconds)} · 注意火候"
                    } else {
                        "计时到点"
                    },
                    color = KitchenColors.adaptiveRose(),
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
        KitchenIcons.ChefPot,
        KitchenIcons.SettingsGear,
    )
    val selectedTab = state.selectedTabIndex.coerceIn(0, MainNavTab.entries.lastIndex)
    val timerBadgeCount = state.activeTimerCountBadge

    TabBar {
        MainNavTab.entries.forEachIndexed { idx, tab ->
            item(
                selected = selectedTab == idx,
                onClick = { state.selectedTabIndex = idx },
                mainContent = {
                    Icon(
                        painter = icons[idx],
                        contentDescription = tab.title,
                        modifier = Modifier.size(22.dp),
                    )
                },
                badge = if (tab == MainNavTab.GUIDE && timerBadgeCount > 0) {
                    { NumberBadge(number = timerBadgeCount) }
                } else {
                    null
                },
                supportContent = { Text(tab.title) },
            )
        }
    }
}
