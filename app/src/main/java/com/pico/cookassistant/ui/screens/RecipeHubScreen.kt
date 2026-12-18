package com.pico.cookassistant.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.data.local.SampleRecipes
import com.pico.cookassistant.data.remote.LlmRecipeClient
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.model.BilibiliCandidate
import com.pico.cookassistant.domain.model.CookwareType
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.domain.model.RecipeSourceType
import com.pico.cookassistant.domain.model.StepActivityType
import com.pico.cookassistant.domain.model.StoveType
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.MainNavTab
import com.pico.cookassistant.ui.components.KitchenMrEntryButton
import com.pico.cookassistant.ui.components.KitchenPrepSidebarButton
import com.pico.cookassistant.ui.components.KitchenTimerSidebarButton
import com.pico.cookassistant.ui.components.NetworkOrLocalImage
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
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SearchField
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentControlDefaults
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TitleAlignment
import com.pico.spatial.ui.design.TitleBar
import com.pico.spatial.ui.design.ToggleableChip
import com.pico.spatial.ui.design.containerCornerRadius
import com.pico.spatial.ui.design.itemContentPadding
import com.pico.spatial.ui.design.textStyle
import com.pico.spatial.ui.design.windows.Sheet

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeHubScreen(
    state: CookingStateHolder,
    onEnterMrWorkspace: () -> Unit,
) {
    var searchMode by remember { mutableIntStateOf(0) } // 0 = 搜教程/链接, 1 = AI 定制
    var queryInput by remember { mutableStateOf("") }
    var showEquipmentSheet by remember { mutableStateOf(false) }

    val submitQuery: (String) -> Unit = { text ->
        if (searchMode == 0) {
            state.searchOrImportExternalTutorial(text)
        } else {
            state.generateAiCustomRecipe(text)
        }
    }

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
                        text = "菜谱库",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = state.activeGuideRecipe?.let {
                            "当前跟做：《${it.title}》 · ${state.equipmentProfile.shortSummary}"
                        } ?: state.equipmentProfile.shortSummary,
                        style = PicoTheme.typography.bodySmall,
                        color = PicoTheme.colorScheme.labelSecondary,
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
                    Text(state.equipmentProfile.stoveType.label)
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
                .padding(start = 32.dp, end = 32.dp, top = 0.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Unified Search & AI Creation Module
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        cornerRadius = KitchenRadii.Card,
                        tone = GlassSurfaceTone.STANDARD,
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val segSize = SegmentControlDefaults.Regular
                    SegmentControl(
                        modifier = Modifier
                            .width(244.dp)
                            .height(segSize.height),
                        cornerRadius = segSize.containerCornerRadius(),
                    ) {
                        listOf("视频 / 网页导入", "AI 菜谱定制").forEachIndexed { idx, label ->
                            SegmentItem(
                                selected = searchMode == idx,
                                onClick = { searchMode = idx },
                                title = { Text(label) },
                                contentPadding = segSize.itemContentPadding(),
                                textStyle = segSize.textStyle(),
                            )
                        }
                    }

                    SearchField(
                        value = queryInput,
                        onValueChange = { queryInput = it },
                        onSearch = { submitQuery(it) },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                text = if (searchMode == 0) "搜菜名，或粘贴 B站 / 下厨房 / 小红书链接" else "输入想做的菜名、食材或忌口偏好",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )

                    Button(
                        onClick = { submitQuery(queryInput) },
                        enabled = !state.isBusyLoading,
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                        leadingIcon = {
                            Icon(
                                painter = if (searchMode == 0) KitchenIcons.VideoWindow else KitchenIcons.SparkleAi,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    ) {
                        Text(
                            text = if (searchMode == 0) "检索导入" else "生成菜谱",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val suggestions = if (searchMode == 0) {
                        listOf("鱼香肉丝", "红烧肉", "酸辣土豆丝", "水煮肉片", "糖醋里脊")
                    } else {
                        SampleRecipes.quickPromptChips.take(5)
                    }
                    suggestions.forEach { kw ->
                        ButtonChip(
                            label = { Text(kw) },
                            onClick = {
                                queryInput = kw
                                submitQuery(kw)
                            },
                        )
                    }
                }
            }

            if (state.isBusyLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            cornerRadius = KitchenRadii.Inner,
                            tone = GlassSurfaceTone.ACCENT_ICE,
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = state.loadingMessage.ifBlank { "AI 正在解析菜谱与火候时长…" },
                            style = PicoTheme.typography.titleSmall,
                            color = PicoTheme.colorScheme.labelPrimary,
                        )
                    }
                    Button(
                        onClick = { state.cancelBusyLoading() },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) {
                        Text("取消")
                    }
                }
            }

            if (state.bilibiliCandidates.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            cornerRadius = KitchenRadii.Card,
                            tone = GlassSurfaceTone.STANDARD,
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "检索到 ${state.bilibiliCandidates.size} 个实操视频教程",
                            style = PicoTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Button(
                            onClick = { state.clearBilibiliCandidates() },
                            size = ButtonDefaults.Small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = PicoTheme.colorScheme.labelSecondary,
                            ),
                        ) {
                            Text("收起")
                        }
                    }

                    state.bilibiliCandidates.forEach { cand ->
                        BilibiliCandidateRow(cand = cand, state = state)
                    }
                }
            }

            // 2-Column Recipe Gallery (single active dish selection)
            val activeRecipeId = state.activeGuideRecipe?.id
            val rows = state.allRecipes.chunked(2)
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    pair.forEach { recipe ->
                        RecipeSpatialCard(
                            recipe = recipe,
                            isSelected = recipe.id == activeRecipeId,
                            savedStepIndex = state.stepIndexByRecipe[recipe.id] ?: 0,
                            state = state,
                            onOpenDetail = { state.detailSheetRecipeId = recipe.id },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    val detailRecipe = state.allRecipes.firstOrNull { it.id == state.detailSheetRecipeId }
    if (detailRecipe != null) {
        RecipeDetailSheet(
            recipe = detailRecipe,
            state = state,
            onDismiss = { state.detailSheetRecipeId = null },
            onEnterMrWorkspace = {
                state.openRecipeForCooking(detailRecipe.id, switchToGuideTab = false)
                state.detailSheetRecipeId = null
                onEnterMrWorkspace()
            },
        )
    }

    if (showEquipmentSheet) {
        KitchenEquipmentSheet(
            state = state,
            showRecalibrateAction = false,
            onClose = { showEquipmentSheet = false },
        )
    }
}

@Composable
private fun BilibiliCandidateRow(
    cand: BilibiliCandidate,
    state: CookingStateHolder,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                cornerRadius = KitchenRadii.Inner,
                tone = GlassSurfaceTone.RECESSED,
                interactiveHover = !state.isBusyLoading,
            )
            .clickable(enabled = !state.isBusyLoading) { state.importBilibiliCandidate(cand.bvid) }
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cand.coverUrl.isNotBlank()) {
            NetworkOrLocalImage(
                urlOrPath = cand.coverUrl,
                contentDescription = cand.title,
                modifier = Modifier
                    .width(114.dp)
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = cand.title,
                style = PicoTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${cand.author} · ${TimeFormat.formatClock(cand.durationSeconds)}",
                    style = PicoTheme.typography.bodyTiny,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
                if (cand.aiRecommendReason.isNotBlank()) {
                    Text(
                        text = cand.aiRecommendReason,
                        style = PicoTheme.typography.bodyTiny,
                        color = KitchenColors.adaptiveChampagne(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Button(
            onClick = { state.importBilibiliCandidate(cand.bvid) },
            enabled = !state.isBusyLoading,
            size = ButtonDefaults.Small,
            colors = ButtonDefaults.buttonColors(
                containerColor = KitchenColors.PearlPrimary,
                contentColor = KitchenColors.InkDark,
            ),
        ) {
            Text("AI 拆解导入", fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Architectural Spatial Recipe Card:
 * - Card tap opens [RecipeDetailSheet] cleanly (never accidentally clears selection).
 * - Dedicated top-right pill toggles inclusion in today's multi-dish menu.
 * - Primary CTA preserves saved step progress when resuming.
 */
@Composable
private fun RecipeSpatialCard(
    recipe: Recipe,
    isSelected: Boolean,
    savedStepIndex: Int,
    state: CookingStateHolder,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val aura = dishPalette.glow
    val tone = if (isSelected) GlassSurfaceTone.ELEVATED else GlassSurfaceTone.STANDARD
    val offlineFallback = remember(recipe.title) { LlmRecipeClient.fallbackBundledDishCover(recipe.title) }

    Column(
        modifier = modifier
            .liquidGlassSurface(
                elevationZ = if (isSelected) 8f else 0f,
                cornerRadius = KitchenRadii.Card,
                tone = tone,
                interactiveHover = true,
                customAccent = if (isSelected) dishPalette.accent else null,
            )
            .clickable(onClick = onOpenDetail),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
                .clip(RoundedCornerShape(topStart = KitchenRadii.Card, topEnd = KitchenRadii.Card)),
        ) {
            NetworkOrLocalImage(
                urlOrPath = recipe.coverUrlOrPath.ifBlank { offlineFallback },
                contentDescription = recipe.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                offlineFallbackAssetPath = offlineFallback,
                fallback = { RecipeAuraFallbackArt(aura = aura, title = recipe.title) },
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x660A0E16),
                            0.40f to Color.Transparent,
                            1f to Color(0x380A0E16),
                        ),
                    ),
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .background(Color(0x9E101620), RoundedCornerShape(KitchenRadii.Pill))
                        .border(0.75.dp, Color(0x33FFFFFF), RoundedCornerShape(KitchenRadii.Pill))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${recipe.sourceType.label} · ${recipe.difficulty}",
                        style = PicoTheme.typography.labelSmall,
                        color = Color(0xF0F5F7FA),
                    )
                }

                if (isSelected) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(KitchenRadii.Pill))
                            .background(Color(0xD8142C22))
                            .border(1.dp, KitchenColors.SageBright, RoundedCornerShape(KitchenRadii.Pill))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = KitchenIcons.CheckMark,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = KitchenColors.SageBright,
                        )
                        Text(
                            text = "当前跟做",
                            style = PicoTheme.typography.labelSmall,
                            color = KitchenColors.SageBright,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = recipe.title,
                    style = PicoTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = TimeFormat.formatHumanDuration(recipe.computedTotalSeconds),
                    style = PicoTheme.typography.labelMedium,
                    color = dishPalette.adaptiveTextColor(),
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = KitchenIcons.IngredientBowl,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = PicoTheme.colorScheme.labelSecondary,
                        )
                        Text(
                            text = "${recipe.ingredients.size}项",
                            style = PicoTheme.typography.labelSmall,
                            color = PicoTheme.colorScheme.labelSecondary,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = KitchenIcons.ChefPot,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = PicoTheme.colorScheme.labelSecondary,
                        )
                        Text(
                            text = if (savedStepIndex > 0) {
                                "进行 ${savedStepIndex + 1}/${recipe.steps.size}"
                            } else {
                                "${recipe.steps.size}步"
                            },
                            style = PicoTheme.typography.labelSmall,
                            color = if (savedStepIndex > 0) KitchenColors.adaptiveSage() else PicoTheme.colorScheme.labelSecondary,
                            fontWeight = if (savedStepIndex > 0) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (recipe.id !in SampleRecipes.builtinIds && recipe.sourceType != RecipeSourceType.BUILTIN) {
                        IconButton(
                            onClick = { state.deleteCustomRecipe(recipe.id) },
                            size = IconButtonDefaults.Small,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color.Transparent,
                                contentColor = PicoTheme.colorScheme.labelTertiary,
                            ),
                        ) {
                            Icon(
                                painter = KitchenIcons.TrashBin,
                                contentDescription = "移除菜谱",
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }

                    Button(
                        onClick = { state.openRecipeForCooking(recipe.id) },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) KitchenColors.PearlPrimary else KitchenColors.GlassControlFill,
                            contentColor = if (isSelected) KitchenColors.InkDark else PicoTheme.colorScheme.labelPrimary,
                        ),
                        leadingIcon = {
                            Icon(
                                painter = KitchenIcons.PlayTriangle,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                            )
                        },
                    ) {
                        Text(
                            text = if (savedStepIndex > 0) "继续" else "跟做",
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full Recipe Detail Sheet ("菜谱详情界面"):
 * Lets users preview ingredients, dosages, steps, safety notes, and enter MR or Planar cooking.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeDetailSheet(
    recipe: Recipe,
    state: CookingStateHolder,
    onDismiss: () -> Unit,
    onEnterMrWorkspace: () -> Unit,
) {
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val offlineFallback = remember(recipe.title) { LlmRecipeClient.fallbackBundledDishCover(recipe.title) }

    Sheet(
        modifier = Modifier.width(680.dp),
        onDismissRequest = onDismiss,
        title = { Text(recipe.title, fontWeight = FontWeight.Bold) },
        bottom = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                Button(
                    onClick = {
                        state.openRecipeForCooking(recipe.id)
                        onDismiss()
                    },
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlFill,
                        contentColor = PicoTheme.colorScheme.labelPrimary,
                    ),
                ) {
                    Text("平面跟做")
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
                            modifier = Modifier.size(16.dp),
                        )
                    },
                ) {
                    Text("进入 MR 烹饪", fontWeight = FontWeight.SemiBold)
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header overview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NetworkOrLocalImage(
                    urlOrPath = recipe.coverUrlOrPath.ifBlank { offlineFallback },
                    contentDescription = recipe.title,
                    modifier = Modifier
                        .width(148.dp)
                        .height(92.dp)
                        .clip(RoundedCornerShape(KitchenRadii.Inner)),
                    contentScale = ContentScale.Crop,
                    offlineFallbackAssetPath = offlineFallback,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = recipe.summary.ifBlank { "结构化空间烹饪教程" },
                        style = PicoTheme.typography.bodyMediumMultiline,
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DetailMetaChip("预计 ${TimeFormat.formatHumanDuration(recipe.computedTotalSeconds)}", dishPalette.adaptiveTextColor())
                        DetailMetaChip("${recipe.servings} 人份", PicoTheme.colorScheme.labelPrimary)
                        DetailMetaChip("${recipe.ingredients.size} 项食材", PicoTheme.colorScheme.labelPrimary)
                        DetailMetaChip("${recipe.steps.size} 步", PicoTheme.colorScheme.labelPrimary)
                    }
                }
            }

            // Ingredients & Dosages (interactive prep checklist)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "食材与用量（可直接勾选备齐）",
                    style = PicoTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                IngredientChecklistContent(
                    state = state,
                    inMrDarkSurface = false,
                    singleRecipeOverride = recipe,
                )
            }

            // Step Overview
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "烹饪流程（轻捏任意步骤可直接切入）",
                    style = PicoTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                recipe.steps.forEachIndexed { idx, step ->
                    val isPassive = step.activityType == StepActivityType.PASSIVE
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                cornerRadius = KitchenRadii.Inner,
                                tone = GlassSurfaceTone.RECESSED,
                                interactiveHover = true,
                            )
                            .clickable {
                                state.jumpToRecipeStep(recipe.id, idx, switchToGuideTab = true)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = PicoTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = dishPalette.adaptiveTextColor(),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = step.title,
                                    style = PicoTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${step.heatLevel} · ${TimeFormat.formatHumanDuration(step.durationSeconds)}",
                                    style = PicoTheme.typography.bodyTiny,
                                    color = if (isPassive) KitchenColors.adaptiveSage() else KitchenColors.adaptiveAmber(),
                                )
                            }
                            Text(
                                text = step.instruction,
                                style = PicoTheme.typography.bodySmall,
                                color = PicoTheme.colorScheme.labelSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaChip(label: String, textColor: Color) {
    Text(
        text = label,
        style = PicoTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = textColor,
        modifier = Modifier
            .background(KitchenColors.GlassControlSubtle, RoundedCornerShape(KitchenRadii.Pill))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun RecipeAuraFallbackArt(aura: Color, title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x55121824))
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(aura.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(size.width * 0.72f, size.height * 0.35f),
                        radius = size.maxDimension * 0.78f,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title.take(4),
            style = PicoTheme.typography.headlineMedium,
            color = Color.White.copy(alpha = 0.24f),
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Reusable spatial glass Sheet for selecting stove & cookware,
 * with optional one-pinch AI duration recalibration for the active dish.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KitchenEquipmentSheet(
    state: CookingStateHolder,
    showRecalibrateAction: Boolean,
    onClose: () -> Unit,
) {
    Sheet(
        modifier = Modifier.width(560.dp),
        onDismissRequest = onClose,
        title = { Text("厨房灶具与锅具配置", fontWeight = FontWeight.Bold) },
        bottom = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                if (showRecalibrateAction && state.activeGuideRecipe != null) {
                    Button(
                        onClick = {
                            state.recalibrateActiveRecipeForEquipment()
                            onClose()
                        },
                        enabled = !state.isRecalibratingTiming,
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) {
                        Text("AI 按当前设备重算本菜时长", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(
                        onClick = onClose,
                        size = ButtonDefaults.Regular,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) {
                        Text("完成", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "每道菜的火候大小（猛火快炒 / 中火煎 / 小火慢炖）由菜品本身决定；选择你家实际的灶具和锅具，AI 会按升温速度与导热特性校准每一步的真实参考时长。",
                style = PicoTheme.typography.bodySmall,
                color = PicoTheme.colorScheme.labelSecondary,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("灶具类型", style = PicoTheme.typography.labelMedium, color = KitchenColors.adaptiveChampagne())
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StoveType.entries.forEach { stove ->
                        ToggleableChip(
                            label = { Text(stove.label) },
                            isToggleOn = state.equipmentProfile.stoveType == stove,
                            onClick = {
                                state.updateEquipmentProfile(state.equipmentProfile.copy(stoveType = stove))
                            },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("当前锅具", style = PicoTheme.typography.labelMedium, color = KitchenColors.adaptiveChampagne())
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CookwareType.entries.forEach { cw ->
                        ToggleableChip(
                            label = { Text(cw.label) },
                            isToggleOn = state.equipmentProfile.cookwareType == cw,
                            onClick = {
                                state.updateEquipmentProfile(state.equipmentProfile.copy(cookwareType = cw))
                            },
                        )
                    }
                }
            }
        }
    }
}
