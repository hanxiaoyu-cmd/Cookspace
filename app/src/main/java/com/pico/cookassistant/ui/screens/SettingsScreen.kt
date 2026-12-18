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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pico.cookassistant.domain.model.CookwareType
import com.pico.cookassistant.domain.model.LlmProviderPreset
import com.pico.cookassistant.domain.model.StoveType
import com.pico.cookassistant.ui.CookingStateHolder
import com.pico.cookassistant.ui.components.KitchenMrEntryButton
import com.pico.cookassistant.ui.components.KitchenPrepSidebarButton
import com.pico.cookassistant.ui.components.KitchenTimerSidebarButton
import com.pico.cookassistant.ui.theme.GlassSurfaceTone
import com.pico.cookassistant.ui.theme.KitchenColors
import com.pico.cookassistant.ui.theme.KitchenRadii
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
fun SettingsScreen(
    state: CookingStateHolder,
    onEnterMrWorkspace: () -> Unit,
) {
    var draft by remember(state.aiSettings) { mutableStateOf(state.aiSettings) }
    var showApiKey by remember { mutableStateOf(false) }
    val latestDraft by rememberUpdatedState(draft)
    val clipboard = LocalClipboardManager.current
    val hasUnsavedChanges = draft != state.aiSettings

    // Auto-save any typed API/model edits when navigating away so XR users never lose typed keys
    DisposableEffect(Unit) {
        onDispose {
            if (latestDraft != state.aiSettings) {
                state.updateAiSettingsConfig(latestDraft, silent = true)
            }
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
                Text(
                    text = "偏好设置",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingActions = {
                KitchenTimerSidebarButton(state = state)
                if (hasUnsavedChanges) {
                    Button(
                        onClick = { state.updateAiSettingsConfig(draft) },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.PearlPrimary,
                            contentColor = KitchenColors.InkDark,
                        ),
                    ) {
                        Text("保存设置", fontWeight = FontWeight.SemiBold)
                    }
                }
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
            // Section 0: Sound Alert Toggle
            ListItem(
                headlineContent = { Text("计时到点提示音") },
                supportingContent = { Text("开启后计时到点与超时将播放声音与空间方位提醒") },
                padding = PaddingValues(16.dp),
                trailingContent = {
                    Switch(
                        checked = state.isSoundAlertEnabled,
                        onCheckedChange = { state.toggleSoundEnabled(it) },
                    )
                },
            )

            // Section 0B: Whole-App Onboarding Guide Replay
            ListItem(
                headlineContent = { Text("应用新手引导") },
                supportingContent = { Text("重新查看选菜、平面双侧翼、MR 挂墙与裸手腕表计时的完整操作指引") },
                padding = PaddingValues(16.dp),
                trailingContent = {
                    Button(
                        onClick = { state.reopenAppOnboarding() },
                        size = ButtonDefaults.Small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KitchenColors.GlassControlFill,
                            contentColor = PicoTheme.colorScheme.labelPrimary,
                        ),
                    ) {
                        Text("查看引导", fontWeight = FontWeight.SemiBold)
                    }
                },
            )

            // Section 1: Kitchen Stove & Cookware Profile
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        cornerRadius = KitchenRadii.Card,
                        tone = GlassSurfaceTone.ELEVATED,
                    )
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "厨房灶具与锅具档案",
                        style = PicoTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "火候大小按各菜品工艺决定；AI 会结合你家的灶具功率与锅具导热特性估算真实烹饪参考时长",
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
                        cornerRadius = KitchenRadii.Card,
                        tone = GlassSurfaceTone.STANDARD,
                    )
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "AI 菜谱与大厨模型",
                        style = PicoTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (hasUnsavedChanges) {
                        Button(
                            onClick = { state.updateAiSettingsConfig(draft) },
                            size = ButtonDefaults.Small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KitchenColors.PearlPrimary,
                                contentColor = KitchenColors.InkDark,
                            ),
                        ) {
                            Text("保存更改", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "API Key（切换页面时将自动保存）",
                            style = PicoTheme.typography.labelSmall,
                            color = PicoTheme.colorScheme.labelSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val clip = clipboard.getText()?.text?.trim().orEmpty()
                                    if (clip.isNotBlank()) {
                                        draft = draft.copy(apiKey = clip)
                                        state.updateAiSettingsConfig(draft)
                                    } else {
                                        state.showToast("剪贴板为空")
                                    }
                                },
                                size = ButtonDefaults.Small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KitchenColors.GlassControlFill,
                                    contentColor = PicoTheme.colorScheme.labelPrimary,
                                ),
                            ) {
                                Text("粘贴剪贴板")
                            }
                            Button(
                                onClick = { showApiKey = !showApiKey },
                                size = ButtonDefaults.Small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = KitchenColors.GlassControlSubtle,
                                    contentColor = PicoTheme.colorScheme.labelSecondary,
                                ),
                            ) {
                                Text(if (showApiKey) "隐藏" else "显示")
                            }
                        }
                    }
                    TextField(
                        value = draft.apiKey,
                        onValueChange = { draft = draft.copy(apiKey = it) },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        placeholder = { Text("sk-...") },
                    )
                }
            }

            // Section 3: Optional custom image API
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
                                cornerRadius = KitchenRadii.Inner,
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
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            placeholder = { Text("生图 Key（留空复用主 Key）") },
                        )
                    }
                }
            }
        }
    }
}
