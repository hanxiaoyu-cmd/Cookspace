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
import com.pico.cookassistant.domain.TimeFormat
import com.pico.cookassistant.domain.model.BilibiliCandidate
import com.pico.cookassistant.domain.model.CookwareType
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.domain.model.RecipeSourceType
import com.pico.cookassistant.domain.model.StoveType
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.MainNavTab
import com.pico.cookassistant.ui.components.NetworkOrLocalImage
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
import com.pico.spatial.ui.foundation.layout.zOffset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeHubScreen(state: CookingStateHolder) {
    var searchMode by remember { mutableIntStateOf(0) } // 0 = 搜教程/链接, 1 = AI 定制
    var queryInput by remember { mutableStateOf("") }
    var showEquipmentSheet by remember { mutableStateOf(false) }

    val selectedCount = state.selectedRecipes.size
    val plan = state.currentSchedulePlan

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
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("今日菜单", fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val sageColor = KitchenColors.adaptiveSage()
                        Icon(
                            painter = if (selectedCount > 0) KitchenIcons.TimerClock else KitchenIcons.RecipeBook,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (selectedCount > 0) sageColor else PicoTheme.colorScheme.labelSecondary,
                        )
                        Text(
                            text = if (selectedCount == 0) {
                                "点选卡片加菜"
                            } else {
                                "$selectedCount 道 · ${TimeFormat.formatHumanDuration(plan.parallelTotalSeconds)}"
                            },
                            style = PicoTheme.typography.bodySmall,
                            color = if (selectedCount > 0) sageColor else PicoTheme.colorScheme.labelSecondary,
                            fontWeight = if (selectedCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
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
                    Text(state.equipmentProfile.stoveType.label)
                }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 32.dp, end = 32.dp, top = 0.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Unified 3D Glass Smart Search & AI Creation Capsule
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        elevationZ = 10f,
                        cornerRadius = 24.dp,
                        tone = GlassSurfaceTone.STANDARD,
                    )
                    .padding(18.dp),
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
                            .width(236.dp)
                            .height(segSize.height),
                        cornerRadius = segSize.containerCornerRadius(),
                    ) {
                        listOf("搜教程 / 链接", "AI 定制").forEachIndexed { idx, label ->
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
                                text = if (searchMode == 0) "搜菜名或粘贴链接" else "描述菜名或口味",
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
                            text = if (searchMode == 0) "导入" else "生成",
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
                            elevationZ = 14f,
                            cornerRadius = 20.dp,
                            tone = GlassSurfaceTone.ACCENT_ICE,
                        )
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = state.loadingMessage.ifBlank { "AI 正在解析菜谱与火候时长…" },
                        style = PicoTheme.typography.titleSmall,
                        color = PicoTheme.colorScheme.labelPrimary,
                    )
                }
            }

            if (state.bilibiliCandidates.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            elevationZ = 10f,
                            cornerRadius = 24.dp,
                            tone = GlassSurfaceTone.STANDARD,
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "为你甄选的实操教程",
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

            // Visual Photo-Hero Recipe Gallery (2 columns)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                            painter = KitchenIcons.RecipeBook,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = PicoTheme.colorScheme.labelPrimary,
                        )
                        Text(
                            text = "菜谱",
                            style = PicoTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = KitchenIcons.StoveBurner,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = PicoTheme.colorScheme.labelTertiary,
                        )
                        Text(
                            text = state.equipmentProfile.shortSummary,
                            style = PicoTheme.typography.bodySmall,
                            color = PicoTheme.colorScheme.labelTertiary,
                        )
                    }
                }

                val rows = state.allRecipes.chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        pair.forEach { recipe ->
                            RecipeGlassCard(
                                recipe = recipe,
                                isSelected = recipe.id in state.selectedRecipeIds,
                                state = state,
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
                elevationZ = 6f,
                cornerRadius = 16.dp,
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
                    .clip(RoundedCornerShape(12.dp)),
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
                        color = KitchenColors.ChampagneAccent,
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
 * Editorial photo-hero 3D Liquid Glass recipe card:
 * Crisp 16:9 culinary cover photography + floating frosted status badges + effortless one-pinch selection.
 */
@Composable
private fun RecipeGlassCard(
    recipe: Recipe,
    isSelected: Boolean,
    state: CookingStateHolder,
    modifier: Modifier = Modifier,
) {
    val dishPalette = DishThemeExtractor.paletteFor(recipe)
    val aura = dishPalette.glow
    val elevation = if (isSelected) 16f else 10f
    val tone = if (isSelected) GlassSurfaceTone.ELEVATED else GlassSurfaceTone.STANDARD

    Column(
        modifier = modifier
            .liquidGlassSurface(
                elevationZ = elevation,
                cornerRadius = 24.dp,
                tone = tone,
                interactiveHover = true,
                customAccent = if (isSelected) dishPalette.accent else null,
            )
            .clickable { state.toggleSelectRecipe(recipe.id) },
    ) {
        // Clean 16:9 Dish / Tutorial Cover Photo (title moved cleanly below to prevent text collision on Bilibili thumbnails)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        ) {
            if (recipe.coverUrlOrPath.isNotBlank()) {
                NetworkOrLocalImage(
                    urlOrPath = recipe.coverUrlOrPath,
                    contentDescription = recipe.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    fallback = { RecipeAuraFallbackArt(aura = aura, title = recipe.title) },
                )
            } else {
                RecipeAuraFallbackArt(aura = aura, title = recipe.title)
            }

            // Gentle top vignette for crisp status badge legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x520A0E16),
                            0.35f to Color.Transparent,
                            1f to Color(0x280A0E16),
                        ),
                    ),
            )

            // Top row: floating 3D frosted source pill (left) + selection crystal orb (right)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .zOffset { 20f }
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .background(Color(0x88101620), RoundedCornerShape(999.dp))
                        .border(0.75.dp, Color(0x3DFFFFFF), RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${recipe.sourceType.label} · ${recipe.difficulty}",
                        style = PicoTheme.typography.labelSmall,
                        color = Color(0xEBF5F7FA),
                    )
                }

                if (isSelected) {
                    Row(
                        modifier = Modifier
                            .background(Color(0xCC12281F), RoundedCornerShape(999.dp))
                            .border(1.dp, KitchenColors.SageBright, RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = KitchenIcons.CheckMark,
                            contentDescription = "已选入今日菜单",
                            modifier = Modifier.size(13.dp),
                            tint = KitchenColors.SageBright,
                        )
                        Text(
                            text = "已选",
                            style = PicoTheme.typography.labelSmall,
                            color = KitchenColors.SageBright,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(0x66101620))
                            .border(1.dp, Color(0x55FFFFFF), CircleShape),
                    )
                }
            }
        }

        // Separated clean frosted glass footer (Title + Duration on Row 1, Icons + Action on Row 2)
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                            text = "${recipe.ingredients.size}",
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
                            text = "${recipe.steps.size}步",
                            style = PicoTheme.typography.labelSmall,
                            color = PicoTheme.colorScheme.labelSecondary,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    Button(
                        onClick = { state.jumpToRecipeStep(recipe.id, 0, switchToGuideTab = true) },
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
                            text = "跟做",
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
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
 * Reusable spatial glass Sheet for selecting stove, cookware & heat style,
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
                Text("灶具类型", style = PicoTheme.typography.labelMedium, color = KitchenColors.ChampagneAccent)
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
                Text("当前锅具", style = PicoTheme.typography.labelMedium, color = KitchenColors.ChampagneAccent)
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
