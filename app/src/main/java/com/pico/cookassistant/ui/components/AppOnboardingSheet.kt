package com.pico.cookassistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenIcons
import com.pico.cookassistant.ui.theme.KitchenRadii
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.Sheet

enum class OnboardingVisualKind {
    RECIPE_AND_AI,
    PLANAR_WINGS,
    MR_STAGE_WALL,
    HAND_AND_WRIST,
}

data class OnboardingHighlightItem(
    val title: String,
    val detail: String,
)

data class OnboardingPageSpec(
    val stepLabel: String,
    val title: String,
    val subtitle: String,
    val visualKind: OnboardingVisualKind,
    val highlights: List<OnboardingHighlightItem>,
)

object AppOnboardingCatalog {
    val pages: List<OnboardingPageSpec> = listOf(
        OnboardingPageSpec(
            stepLabel = "1. 选菜与 AI",
            title = "搜菜、导链接与厨具校准",
            subtitle = "内置 B 站真实美食教程，也支持直接导入网页链接或让 AI 按你家灶具生成单菜步骤。",
            visualKind = OnboardingVisualKind.RECIPE_AND_AI,
            highlights = listOf(
                OnboardingHighlightItem(
                    title = "B 站搜索 / 链接直导",
                    detail = "在「菜谱」页输入菜名或粘贴 B 站、下厨房、小红书链接，自动提取章节与视频同步点。",
                ),
                OnboardingHighlightItem(
                    title = "厨房灶具档案 + 大模型定制",
                    detail = "右上角可选燃气灶 / 电磁炉与锅具；在「设置」填入 API Key 后即可开启 AI 定制与时长重校准。",
                ),
                OnboardingHighlightItem(
                    title = "详情预览与任意步骤直达",
                    detail = "轻点菜谱卡片查看全部食材克数与步骤节拍，点击任意步骤即可直接开做。",
                ),
            ),
        ),
        OnboardingPageSpec(
            stepLabel = "2. 平面双侧翼",
            title = "专注单菜跟做与左右 14° 侧翼舱",
            subtitle = "Shared Space 主窗口专注当前这一道菜，备料与多路计时分别悬浮在左右两侧不遮主画面。",
            visualKind = OnboardingVisualKind.PLANAR_WINGS,
            highlights = listOf(
                OnboardingHighlightItem(
                    title = "左翼备料舱 · 右翼计时舱",
                    detail = "点顶栏左上「备料」与右上「计时器」，可展开 14° 空间侧翼窗口勾选食材并一键定时。",
                ),
                OnboardingHighlightItem(
                    title = "步内用量内联 + 视频循环",
                    detail = "每一步自动带出该步用到的食材克数与防溅防糊提示，教学视频支持 A-B 本步循环与变速。",
                ),
                OnboardingHighlightItem(
                    title = "暂离冻结 · 出锅打卡 · 5 秒撤销",
                    detail = "中途离开灶台点「暂离」可统一暂停计时与视频，做完点「完成出锅」记录口味评价。",
                ),
            ),
        ),
        OnboardingPageSpec(
            stepLabel = "3. MR 实景厨房",
            title = "彩色透视灶台、挂墙开关与 2D 空间闹钟",
            subtitle = "点击任意页面右上角「MR 实景」即可把步骤、视频与闹钟带到真实灶台旁。",
            visualKind = OnboardingVisualKind.MR_STAGE_WALL,
            highlights = listOf(
                OnboardingHighlightItem(
                    title = "挂墙开关：自由悬停 ↔ 自动贴墙",
                    detail = "底部 Dock 栏「挂墙」关闭时可随意拖动摆放面板；开启后自动识别并吸附到前方墙面。",
                ),
                OnboardingHighlightItem(
                    title = "主面板原地切换步骤与食材",
                    detail = "MR 主面板支持「当前步骤 | 食材」直接切换，四角捏合可无遮挡缩放面板大小。",
                ),
                OnboardingHighlightItem(
                    title = "可展开 2D 空间闹钟图标（最多 4 路）",
                    detail = "平时收缩为精致 2D 走针闹钟不挡视线，点击即原地展开调时面板，响铃带有空间方位音。",
                ),
            ),
        ),
        OnboardingPageSpec(
            stepLabel = "4. 裸手与腕表",
            title = "湿手防误触手势与抬腕可调计时器",
            subtitle = "炒菜双手沾油沾水不想碰窗口？直接用大拇指翻步、抬手看手腕调闹钟。",
            visualKind = OnboardingVisualKind.HAND_AND_WRIST,
            highlights = listOf(
                OnboardingHighlightItem(
                    title = "右手竖大拇指 → 下一步 · 左手竖大拇指 → 上一步",
                    detail = "在前方视野停稳保持约 0.5 秒走满进度条即可切步；闹钟响铃时任意手竖大拇指可原地停响。",
                ),
                OnboardingHighlightItem(
                    title = "抬起手看手腕 → 腕上计时器界面",
                    detail = "像看手表一样抬腕注视手腕，腕上方即展开可调节计时器，支持滑块、±30s / ±1分、暂停、重置与新建。",
                ),
                OnboardingHighlightItem(
                    title = "防遮挡保活 + 设置页随时重看",
                    detail = "用另一只手点按腕上按钮时窗口会自动保持开启，后续也可随时在「设置 → 应用新手引导」再次打开。",
                ),
            ),
        ),
    )

    fun clampOrAdvancePage(currentIndex: Int, delta: Int): Int =
        (currentIndex + delta).coerceIn(0, pages.lastIndex)
}

/**
 * First-launch whole-app onboarding walkthrough modal with one-tap Skip at every stage.
 */
@Composable
fun AppOnboardingSheet(
    onDismissOrSkip: () -> Unit,
    onEnterMrWorkspace: () -> Unit,
) {
    val pages = AppOnboardingCatalog.pages
    var pageIndex by remember { mutableIntStateOf(0) }
    val page = pages[pageIndex.coerceIn(0, pages.lastIndex)]
    val isFirstPage = pageIndex == 0
    val isLastPage = pageIndex == pages.lastIndex

    Sheet(
        modifier = Modifier.width(720.dp),
        onDismissRequest = onDismissOrSkip,
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = KitchenIcons.ChefPot,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = KitchenColors.adaptiveChampagne(),
                )
                Text("欢迎使用 Cookspace · 新手导览", fontWeight = FontWeight.Bold)
            }
        },
        bottom = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onDismissOrSkip,
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.GlassControlSubtle,
                        contentColor = PicoTheme.colorScheme.labelSecondary,
                    ),
                ) {
                    Text(if (isLastPage) "跳过并关闭" else "跳过引导")
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isFirstPage) {
                        Button(
                            onClick = { pageIndex = AppOnboardingCatalog.clampOrAdvancePage(pageIndex, -1) },
                            size = ButtonDefaults.Regular,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.GlassControlFill,
                                contentColor = PicoTheme.colorScheme.labelPrimary,
                            ),
                            leadingIcon = {
                                Icon(
                                    painter = KitchenIcons.ChevronLeft,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                        ) {
                            Text("上一步")
                        }
                    }

                    if (!isLastPage) {
                        Button(
                            onClick = { pageIndex = AppOnboardingCatalog.clampOrAdvancePage(pageIndex, +1) },
                            size = ButtonDefaults.Regular,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.PearlPrimary,
                                contentColor = KitchenColors.InkDark,
                            ),
                            trailingIcon = {
                                Icon(
                                    painter = KitchenIcons.ChevronRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                        ) {
                            Text("下一步 (${pageIndex + 1}/${pages.size})", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = onEnterMrWorkspace,
                            size = ButtonDefaults.Regular,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.GlassControlFill,
                                contentColor = PicoTheme.colorScheme.labelPrimary,
                            ),
                            leadingIcon = {
                                Icon(
                                    painter = KitchenIcons.SpatialCube,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                        ) {
                            Text("直接体验 MR")
                        }

                        Button(
                            onClick = onDismissOrSkip,
                            size = ButtonDefaults.Regular,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.PearlPrimary,
                                contentColor = KitchenColors.InkDark,
                            ),
                            leadingIcon = {
                                Icon(
                                    painter = KitchenIcons.CheckMark,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                        ) {
                            Text("开始使用", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 415.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 4-step progress & direct tab pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pages.forEachIndexed { idx, spec ->
                    val selected = idx == pageIndex
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) KitchenColors.PearlPrimary else KitchenColors.GlassControlSubtle,
                            )
                            .clickable { pageIndex = idx }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = spec.stepLabel,
                            style = PicoTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) KitchenColors.InkDark else PicoTheme.colorScheme.labelSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Title & summary
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = page.title,
                    style = PicoTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = PicoTheme.colorScheme.labelPrimary,
                )
                Text(
                    text = page.subtitle,
                    style = PicoTheme.typography.bodySmall,
                    color = PicoTheme.colorScheme.labelSecondary,
                )
            }

            // Visual schematic card for current stage
            OnboardingVisualSchematic(kind = page.visualKind)

            // 3 concise highlight cards
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                page.highlights.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                cornerRadius = KitchenRadii.Inner,
                                tone = GlassSurfaceTone.STANDARD,
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(KitchenColors.ChampagneSoft, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = PicoTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = KitchenColors.adaptiveChampagne(),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = PicoTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = PicoTheme.colorScheme.labelPrimary,
                            )
                            Text(
                                text = item.detail,
                                style = PicoTheme.typography.bodySmall,
                                color = PicoTheme.colorScheme.labelSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingVisualSchematic(kind: OnboardingVisualKind) {
    val cards: List<Triple<Painter, String, String>> = when (kind) {
        OnboardingVisualKind.RECIPE_AND_AI -> listOf(
            Triple(KitchenIcons.RecipeBook, "搜 B 站 / 贴链接", "自动提取章节时间轴"),
            Triple(KitchenIcons.StoveBurner, "厨具档案校准", "燃气 / 电磁炉匹配时长"),
            Triple(KitchenIcons.SparkleAi, "AI 单菜定制", "设置页填 Key 即启用"),
        )
        OnboardingVisualKind.PLANAR_WINGS -> listOf(
            Triple(KitchenIcons.IngredientBowl, "左翼 14° 备料舱", "单菜食材实时勾选"),
            Triple(KitchenIcons.ChefPot, "中央主步骤空间", "步内用量 + 防溅提示"),
            Triple(KitchenIcons.TimerClock, "右翼 14° 计时舱", "预设火候一键定时"),
        )
        OnboardingVisualKind.MR_STAGE_WALL -> listOf(
            Triple(KitchenIcons.ResetCenter, "挂墙独立开关", "贴合前墙 ↔ 自由悬停"),
            Triple(KitchenIcons.SpatialCube, "步骤 / 食材双视图", "四角捏合无遮挡缩放"),
            Triple(KitchenIcons.AlarmClock, "2D 可展开闹钟", "平时图标 · 点开调时"),
        )
        OnboardingVisualKind.HAND_AND_WRIST -> listOf(
            Triple(KitchenIcons.ThumbsUp, "左手 👍 上一步", "稳态保持 0.5 秒退步"),
            Triple(KitchenIcons.AlarmClock, "抬腕看表 调计时", "直接滑块/±1分/重置"),
            Triple(KitchenIcons.ThumbsUp, "右手 👍 下一步", "响铃时任意手原地停响"),
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                cornerRadius = KitchenRadii.Inner,
                tone = GlassSurfaceTone.RECESSED,
            )
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        cards.forEachIndexed { idx, (icon, label, desc) ->
            val accentTint: Color = when (idx) {
                0 -> KitchenColors.adaptiveChampagne()
                1 -> KitchenColors.adaptiveIce()
                else -> KitchenColors.adaptiveSage()
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .liquidGlassSurface(
                        cornerRadius = 12.dp,
                        tone = GlassSurfaceTone.ELEVATED,
                    )
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    painter = icon,
                    contentDescription = label,
                    modifier = Modifier.size(20.dp),
                    tint = accentTint,
                )
                Text(
                    text = label,
                    style = PicoTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = PicoTheme.colorScheme.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = desc,
                    style = PicoTheme.typography.bodyTiny,
                    color = PicoTheme.colorScheme.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
