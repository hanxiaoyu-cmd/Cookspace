package com.pico.cookassistant.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.domain.model.IngredientItem
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.MainNavTab
import com.pico.cookassistant.ui.theme.DishThemeExtractor
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Checkbox
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.LinearProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TitleAlignment
import com.pico.spatial.ui.design.TitleBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrepChecklistScreen(state: CookingStateHolder) {
    val dishes = state.selectedRecipes
    val allKeys = dishes.flatMap { r -> r.ingredients.map { it.uniqueKey(r.id) } }
    val checkedCount = allKeys.count { it in state.checkedPrepKeys }
    val totalCount = allKeys.size.coerceAtLeast(1)
    val progress = if (allKeys.isEmpty()) 0f else (checkedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
    val allReady = checkedCount == allKeys.size && allKeys.isNotEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        TitleBar(
            modifier = Modifier.fillMaxWidth(),
            titleAlignment = TitleAlignment.Center,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("餐前备料", fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val sageColor = KitchenColors.adaptiveSage()
                        Icon(
                            painter = KitchenIcons.IngredientBowl,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (allReady) sageColor else PicoTheme.colorScheme.labelSecondary,
                        )
                        Text(
                            text = when {
                                dishes.isEmpty() -> "未选菜"
                                allReady -> "已全部备齐"
                                else -> "$checkedCount / ${allKeys.size}"
                            },
                            style = PicoTheme.typography.bodySmall,
                            color = if (allReady) sageColor else PicoTheme.colorScheme.labelSecondary,
                            fontWeight = if (allReady) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            },
            trailingActions = {
                if (dishes.isNotEmpty()) {
                    Button(
                        onClick = { state.resetPrepItemsForSelected() },
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                        leadingIcon = {
                            Icon(
                                painter = KitchenIcons.ResetCenter,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                    ) {
                        Text("重置")
                    }
                    Button(
                        onClick = { state.selectedTabIndex = MainNavTab.GUIDE.ordinal },
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                        leadingIcon = {
                            Icon(
                                painter = KitchenIcons.PlayTriangle,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        },
                    ) {
                        Text("开火", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
        )

        if (dishes.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 24.dp),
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
                        text = "今日备料清单为空",
                        style = PicoTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "在「菜谱」页轻捏想要制作的菜品卡片，它所需的精准食材与克数就会自动出现在这里。",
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
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 32.dp, end = 32.dp, top = 0.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )

                dishes.forEach { recipe ->
                    DishIngredientSection(recipe = recipe, state = state)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DishIngredientSection(
    recipe: Recipe,
    state: CookingStateHolder,
) {
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = recipe.title,
                style = PicoTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${recipe.servings} 人份",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelTertiary,
            )
        }

        val grouped = recipe.ingredients.groupBy { it.category }
        grouped.forEach { (category, items) ->
            val catIcon = when (category) {
                "调料" -> KitchenIcons.SeasoningBottle
                "配料" -> KitchenIcons.LeafVeggie
                else -> KitchenIcons.IngredientBowl
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val dishCatColor = dishPalette.adaptiveTextColor()
                    Icon(
                        painter = catIcon,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = dishCatColor,
                    )
                    Text(
                        text = category,
                        style = PicoTheme.typography.labelMedium,
                        color = dishCatColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items.forEach { ing ->
                        PrepIngredientGlassCard(
                            recipeId = recipe.id,
                            item = ing,
                            accentColor = dishPalette.accent,
                            state = state,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrepIngredientGlassCard(
    recipeId: String,
    item: IngredientItem,
    accentColor: androidx.compose.ui.graphics.Color,
    state: CookingStateHolder,
) {
    val key = item.uniqueKey(recipeId)
    val isChecked = key in state.checkedPrepKeys

    Row(
        modifier = Modifier
            .width(296.dp)
            .liquidGlassSurface(
                elevationZ = if (isChecked) 0f else 12f,
                cornerRadius = 18.dp,
                tone = if (isChecked) GlassSurfaceTone.RECESSED else GlassSurfaceTone.ELEVATED,
                interactiveHover = true,
                customAccent = if (isChecked) null else accentColor,
            )
            .clickable { state.togglePrepItem(key) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(
            checked = isChecked,
            onCheckedChange = { state.togglePrepItem(key) },
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.name,
                style = PicoTheme.typography.titleSmall,
                fontWeight = if (isChecked) FontWeight.Normal else FontWeight.SemiBold,
                color = if (isChecked) {
                    PicoTheme.colorScheme.labelTertiary
                } else {
                    PicoTheme.colorScheme.labelPrimary
                },
            )
            Text(
                text = item.amount,
                style = PicoTheme.typography.bodyTiny,
                color = if (isChecked) {
                    PicoTheme.colorScheme.labelQuaternary
                } else {
                    accentColor
                },
            )
        }
    }
}
