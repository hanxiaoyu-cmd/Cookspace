package com.pico.cookassistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.domain.model.IngredientItem
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.theme.DishThemeExtractor
import com.pico.cookassistant.ui.theme.EnableWideGamutWindow
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.KitchenRadii
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.cookassistant.ui.theme.mrReadablePill
import com.pico.spatial.ui.design.Checkbox
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.LinearProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TitleAlignment
import com.pico.spatial.ui.design.TitleBar

/**
 * Left-wing 14° Y-axis inward-tilted Subwindow:
 * Dedicated interactive ingredient & prep checklist sidebar.
 */
@Composable
fun KitchenPrepWingCabin(
    state: CookingStateHolder,
    onClose: () -> Unit,
) {
    EnableWideGamutWindow()
    val recipe = state.activeGuideRecipe
    val allKeys = recipe?.let { r -> r.ingredients.map { it.uniqueKey(r.id) } }.orEmpty()
    val checkedCount = allKeys.count { it in state.checkedPrepKeys }

    Column(modifier = Modifier.fillMaxSize()) {
        TitleBar(
            modifier = Modifier.fillMaxWidth(),
            titleAlignment = TitleAlignment.Center,
            title = {
                Text(
                    text = recipe?.let { "${it.title} · 备料" } ?: "食材清单",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
                        contentDescription = "收起食材清单",
                        modifier = Modifier.size(18.dp),
                    )
                }
            },
            trailingActions = {
                if (checkedCount > 0) {
                    IconButton(
                        onClick = { state.resetPrepItemsForSelected() },
                        size = IconButtonDefaults.Small,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = PicoTheme.colorScheme.labelSecondary,
                        ),
                    ) {
                        Icon(
                            painter = KitchenIcons.ResetCenter,
                            contentDescription = "重置已勾食材",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IngredientChecklistContent(
                state = state,
                inMrDarkSurface = false,
            )
        }
    }
}

/**
 * Reusable categorized ingredient checklist shared between Planar Prep Sidebar, Recipe Detail, and MR Step Panel.
 */
@Composable
fun IngredientChecklistContent(
    state: CookingStateHolder,
    inMrDarkSurface: Boolean,
    singleRecipeOverride: Recipe? = null,
) {
    val targetRecipe = singleRecipeOverride ?: state.activeGuideRecipe
    val dishes = listOfNotNull(targetRecipe)
    val allKeys = dishes.flatMap { r -> r.ingredients.map { it.uniqueKey(r.id) } }
    val checkedCount = allKeys.count { it in state.checkedPrepKeys }
    val totalCount = allKeys.size.coerceAtLeast(1)
    val progress = if (allKeys.isEmpty()) 0f else (checkedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
    val allReady = checkedCount == allKeys.size && allKeys.isNotEmpty()
    val sageColor = if (inMrDarkSurface) KitchenColors.SageBright else KitchenColors.adaptiveSage()
    val primaryText = if (inMrDarkSurface) KitchenColors.MrTextPrimary else PicoTheme.colorScheme.labelPrimary
    val secondaryText = if (inMrDarkSurface) KitchenColors.MrTextSecondary else PicoTheme.colorScheme.labelSecondary

    if (dishes.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (inMrDarkSurface) {
                        Modifier.mrReadablePill(cornerRadius = KitchenRadii.Card)
                    } else {
                        Modifier.liquidGlassSurface(cornerRadius = KitchenRadii.Card, tone = GlassSurfaceTone.STANDARD)
                    },
                )
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painter = KitchenIcons.IngredientBowl,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = sageColor,
            )
            Text(
                text = "暂无需准备的食材",
                style = PicoTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
            )
            Text(
                text = "在菜谱库选择一道想做的菜后，该菜品的食材与用量会展示在此处。",
                style = PicoTheme.typography.bodySmall,
                color = secondaryText,
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (inMrDarkSurface) {
                    Modifier.mrReadablePill(cornerRadius = KitchenRadii.Inner, accentRim = if (allReady) sageColor else null)
                } else {
                    Modifier.liquidGlassSurface(
                        cornerRadius = KitchenRadii.Inner,
                        tone = GlassSurfaceTone.ELEVATED,
                        customAccent = if (allReady) sageColor else null,
                    )
                },
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = KitchenIcons.IngredientBowl,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = if (allReady) sageColor else primaryText,
                )
                Text(
                    text = if (allReady) "全部备齐" else "备料进度",
                    style = PicoTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (allReady) sageColor else primaryText,
                )
            }
            Text(
                text = "$checkedCount / ${allKeys.size}",
                style = PicoTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (allReady) sageColor else secondaryText,
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    dishes.forEach { recipe ->
        SidebarDishIngredientGroup(
            recipe = recipe,
            showDishTitle = false,
            inMrDarkSurface = inMrDarkSurface,
            state = state,
        )
    }
}

@Composable
private fun SidebarDishIngredientGroup(
    recipe: Recipe,
    showDishTitle: Boolean,
    inMrDarkSurface: Boolean,
    state: CookingStateHolder,
) {
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val accentTextColor = if (inMrDarkSurface) dishPalette.accent else dishPalette.adaptiveTextColor()
    val primaryText = if (inMrDarkSurface) KitchenColors.MrTextPrimary else PicoTheme.colorScheme.labelPrimary
    val secondaryText = if (inMrDarkSurface) KitchenColors.MrTextSecondary else PicoTheme.colorScheme.labelSecondary

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showDishTitle) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dishPalette.accent),
                    )
                    Text(
                        text = recipe.title,
                        style = PicoTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${recipe.ingredients.size} 项",
                    style = PicoTheme.typography.bodyTiny,
                    color = secondaryText,
                )
            }
        }

        val grouped = recipe.ingredients.groupBy { it.category }
        grouped.forEach { (category, items) ->
            val catIcon = when (category) {
                "调料" -> KitchenIcons.SeasoningBottle
                "配料" -> KitchenIcons.LeafVeggie
                else -> KitchenIcons.IngredientBowl
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Icon(
                    painter = catIcon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = accentTextColor,
                )
                Text(
                    text = category,
                    style = PicoTheme.typography.labelSmall,
                    color = accentTextColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items.forEach { ing ->
                SidebarIngredientRow(
                    recipeId = recipe.id,
                    item = ing,
                    accentTextColor = accentTextColor,
                    inMrDarkSurface = inMrDarkSurface,
                    state = state,
                )
            }
        }
    }
}

@Composable
private fun SidebarIngredientRow(
    recipeId: String,
    item: IngredientItem,
    accentTextColor: Color,
    inMrDarkSurface: Boolean,
    state: CookingStateHolder,
) {
    val key = item.uniqueKey(recipeId)
    val isChecked = key in state.checkedPrepKeys
    val primaryText = if (inMrDarkSurface) KitchenColors.MrTextPrimary else PicoTheme.colorScheme.labelPrimary
    val secondaryText = if (inMrDarkSurface) KitchenColors.MrTextSecondary else PicoTheme.colorScheme.labelSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (inMrDarkSurface) {
                    Modifier
                        .clip(RoundedCornerShape(KitchenRadii.Inner))
                        .background(
                            if (isChecked) Color(0x400A0E16) else Color(0x88111622),
                            RoundedCornerShape(KitchenRadii.Inner),
                        )
                } else {
                    Modifier.liquidGlassSurface(
                        cornerRadius = KitchenRadii.Inner,
                        tone = if (isChecked) GlassSurfaceTone.RECESSED else GlassSurfaceTone.STANDARD,
                        interactiveHover = true,
                    )
                },
            )
            .clickable { state.togglePrepItem(key) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Checkbox(
            checked = isChecked,
            onCheckedChange = { state.togglePrepItem(key) },
        )
        Text(
            text = item.name,
            modifier = Modifier.weight(1f),
            style = PicoTheme.typography.bodyMedium.copy(
                textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
            ),
            fontWeight = if (isChecked) FontWeight.Normal else FontWeight.SemiBold,
            color = if (isChecked) secondaryText else primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Always keep dosage amount sharply readable even after checking off!
        Text(
            text = item.amount,
            style = PicoTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isChecked) secondaryText else accentTextColor,
            modifier = Modifier
                .background(
                    color = if (inMrDarkSurface) Color(0xAA0A0D14) else KitchenColors.GlassControlSubtle,
                    shape = RoundedCornerShape(8.dp),
                )
                .padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
