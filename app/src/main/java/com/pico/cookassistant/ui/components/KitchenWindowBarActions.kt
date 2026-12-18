package com.pico.cookassistant.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text

@Composable
fun KitchenPrepSidebarButton(state: CookingStateHolder) {
    val activeRecipe = state.activeGuideRecipe
    val prepKeys = activeRecipe?.let { r -> r.ingredients.map { it.uniqueKey(r.id) } }.orEmpty()
    val prepDoneCount = prepKeys.count { it in state.checkedPrepKeys }
    val isExpanded = state.isPrepWingExpanded
    Button(
        onClick = { state.isPrepWingExpanded = !state.isPrepWingExpanded },
        size = ButtonDefaults.Small,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isExpanded) KitchenColors.GlassControlFill else KitchenColors.GlassControlSubtle,
            contentColor = PicoTheme.colorScheme.labelPrimary,
        ),
        leadingIcon = {
            Icon(
                painter = KitchenIcons.IngredientBowl,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        },
    ) {
        Text(
            text = if (prepKeys.isNotEmpty()) "备料 $prepDoneCount/${prepKeys.size}" else "备料",
        )
    }
}

@Composable
fun KitchenTimerSidebarButton(state: CookingStateHolder) {
    val soonest = state.soonestActiveTimer
    val timerCount = state.activeTimerCountBadge
    val isExpanded = state.isSideWingExpanded
    val isUrgent = soonest?.isRinging == true
    Button(
        onClick = { state.isSideWingExpanded = !state.isSideWingExpanded },
        size = ButtonDefaults.Small,
        colors = ButtonDefaults.buttonColors(
            containerColor = when {
                isUrgent -> KitchenColors.RoseGlow
                isExpanded -> KitchenColors.GlassControlFill
                else -> KitchenColors.GlassControlSubtle
            },
            contentColor = if (isUrgent) KitchenColors.adaptiveRose() else PicoTheme.colorScheme.labelPrimary,
        ),
        leadingIcon = {
            Icon(
                painter = KitchenIcons.TimerClock,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        },
    ) {
        val label = when {
            soonest != null && timerCount > 1 -> "${TimeFormat.formatClock(soonest.remainingSeconds)} ($timerCount)"
            soonest != null -> TimeFormat.formatClock(soonest.remainingSeconds)
            else -> "计时器"
        }
        Text(label)
    }
}

@Composable
fun KitchenMrEntryButton(onEnterMrWorkspace: () -> Unit) {
    Button(
        onClick = onEnterMrWorkspace,
        size = ButtonDefaults.Small,
        colors = ButtonDefaults.buttonColors(
            containerColor = KitchenColors.PearlPrimary,
            contentColor = KitchenColors.InkDark,
        ),
        leadingIcon = {
            Icon(
                painter = KitchenIcons.SpatialCube,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        },
    ) {
        Text("MR 实景", fontWeight = FontWeight.SemiBold)
    }
}
