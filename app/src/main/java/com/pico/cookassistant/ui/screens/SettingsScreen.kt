package com.pico.cookassistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.domain.model.CookwareType
import com.pico.cookassistant.domain.model.LlmProviderPreset
import com.pico.cookassistant.domain.model.StoveType
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.liquidGlassSurface
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.ListItem
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Switch
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.design.TitleAlignment
import com.pico.spatial.ui.design.TitleBar
import com.pico.spatial.ui.design.ToggleableChip

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(state: CookingStateHolder) {
    var draft by remember(state.aiSettings) { mutableStateOf(state.aiSettings) }

    Column(modifier = Modifier.fillMaxSize()) {
        TitleBar(
            modifier = Modifier.fillMaxWidth(),
            titleAlignment = TitleAlignment.Center,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("偏好设置", fontWeight = FontWeight.Bold)
                    Text(
                        text = "配置灶具火力与 AI 大厨模型（已预填 DeepSeek API）",
                        style = PicoTheme.typography.bodySmall,
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                }
            },
            trailingActions = {
                Button(
                    onClick = { state.updateAiSettingsConfig(draft) },
                    size = ButtonDefaults.Regular,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KitchenColors.PearlPrimary,
                        contentColor = KitchenColors.InkDark,
                    ),
                ) {
                    Text("保存设置", fontWeight = FontWeight.SemiBold)
                }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 32.dp, end = 32.dp, top = 0.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Section 1: Kitchen Stove, Cookware & Heat Profile
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        elevationZ = 10f,
                        cornerRadius = 24.dp,
                        tone = GlassSurfaceTone.ELEVATED,
                    )
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "厨房灶具与锅具档案",
                        style = PicoTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "火候大小按各菜品工艺自动决定；AI 会结合你的实际灶具功率与锅具导热给出更贴合的参考时长",
                        style = PicoTheme.typography.bodySmall,
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("灶具类型", style = PicoTheme.typography.labelSmall, color = KitchenColors.adaptiveChampagne(), fontWeight = FontWeight.SemiBold)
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
                    Text("常用锅具", style = PicoTheme.typography.labelSmall, color = KitchenColors.adaptiveChampagne(), fontWeight = FontWeight.SemiBold)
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

            // Section 2: AI Recipe & Chef Model
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        elevationZ = 8f,
                        cornerRadius = 24.dp,
                        tone = GlassSurfaceTone.STANDARD,
                    )
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "AI 菜谱与大厨模型",
                    style = PicoTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LlmProviderPreset.entries.forEach { preset ->
                        ToggleableChip(
                            label = { Text(preset.displayName) },
                            isToggleOn = draft.providerPreset == preset,
                            onClick = {
                                draft = draft.copy(
                                    providerPreset = preset,
                                    baseUrl = preset.defaultBaseUrl,
                                    model = preset.defaultModel,
                                )
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(modifier = Modifier.weight(1.3f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "接口地址",
                            style = PicoTheme.typography.labelSmall,
                            color = PicoTheme.colorScheme.labelSecondary,
                        )
                        TextField(
                            value = draft.baseUrl,
                            onValueChange = { draft = draft.copy(baseUrl = it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("https://api.deepseek.com/v1") },
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "模型名称",
                            style = PicoTheme.typography.labelSmall,
                            color = PicoTheme.colorScheme.labelSecondary,
                        )
                        TextField(
                            value = draft.model,
                            onValueChange = { draft = draft.copy(model = it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("deepseek-chat") },
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "API Key（已预填 DeepSeek 密钥，可直接解析 B站菜谱与真实食材）",
                        style = PicoTheme.typography.labelSmall,
                        color = PicoTheme.colorScheme.labelSecondary,
                    )
                    TextField(
                        value = draft.apiKey,
                        onValueChange = { draft = draft.copy(apiKey = it) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("sk-...") },
                    )
                }
            }

            // Section 3: Optional custom image API (auto dish photo matching works even when off)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ListItem(
                    headlineContent = { Text("自定义 AI 生图接口（可选）") },
                    supportingContent = { Text("关闭时也会自动为 AI 生成菜谱匹配高清菜品实拍图") },
                    padding = PaddingValues(16.dp),
                    trailingContent = {
                        Switch(
                            checked = draft.enableStepImages,
                            onCheckedChange = { draft = draft.copy(enableStepImages = it) },
                        )
                    },
                )

                if (draft.enableStepImages) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(
                                elevationZ = 6f,
                                cornerRadius = 18.dp,
                                tone = GlassSurfaceTone.RECESSED,
                            )
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextField(
                            value = draft.imageBaseUrl,
                            onValueChange = { draft = draft.copy(imageBaseUrl = it) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("生图接口地址") },
                        )
                        TextField(
                            value = draft.imageModel,
                            onValueChange = { draft = draft.copy(imageModel = it) },
                            modifier = Modifier.weight(0.8f),
                            placeholder = { Text("dall-e-3") },
                        )
                        TextField(
                            value = draft.imageApiKey,
                            onValueChange = { draft = draft.copy(imageApiKey = it) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("生图 Key（留空复用主 Key）") },
                        )
                    }
                }
            }
        }
    }
}
