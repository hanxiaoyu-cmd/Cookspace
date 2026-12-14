package com.pico.cookassistant.domain.model

const val DEFAULT_DEEPSEEK_API_KEY = ""

enum class StepActivityType(val displayLabel: String) {
    ACTIVE("主动操作·占双手"),
    PASSIVE("被动等待·可并行"),
}

enum class ActionVisualTag(
    val title: String,
    val subtitle: String,
    val badgeCode: String,
) {
    PREP("备菜切配", "改刀 · 腌制 · 调碗汁", "PREP"),
    BOIL("沸水焯烫", "去腥 · 断生 · 控水", "BOIL"),
    STEAM("大火蒸制", "水沸上锅 · 锁住鲜嫩", "STEAM"),
    SIMMER("焖炖入味", "盖盖中小火 · 慢煨融合", "SIMMER"),
    SAUCE("收汁提亮", "大火翻匀 · 汤汁挂壁", "SAUCE"),
    PLATE("激香装盘", "热油泼香 · 趁热出锅", "PLATE"),
    FRY("热锅翻炒", "猛火快炒 · 锅气激发", "FRY"),
}

enum class RecipeSourceType(val label: String) {
    BUILTIN("内置经典"),
    BILIBILI("B站教程"),
    AI_GENERATED("AI定制"),
    WEB_LINK("图文食谱"),
}

enum class StoveType(val label: String, val aiDesc: String) {
    GAS("燃气明火", "家用天然气/液化气燃气灶，升温快、锅气足，爆炒效率高"),
    INDUCTION("电磁炉 / 电陶炉", "2100W家用电磁炉或电陶炉，底部受热集中，爆炒升温略慢于明火"),
    LOW_POWER("小功率电锅 / 卡式炉", "便携卡式炉或多功能电煮锅，火力偏温和，需适当延长翻炒与烧沸时间"),
}

enum class CookwareType(val label: String, val aiDesc: String) {
    CARBON_STEEL_WOK("熟铁炒锅", "传统中式熟铁炒锅，导热极快，适合大火快炒"),
    NON_STICK_PAN("不粘平底锅", "家用不粘涂层锅，忌空锅猛火干烧，宜中小火至中大火稳妥烹制"),
    CLAY_OR_CAST_IRON("砂锅 / 铸铁锅", "锅壁蓄热强、保温久，升温稍慢但焖炖省火且易软烂"),
    STEAMER_OR_MULTI("蒸锅 / 多功能锅", "适合蒸煮焖炖，冷水烧沸上汽需要额外预热时间"),
}

data class KitchenEquipmentProfile(
    val stoveType: StoveType = StoveType.GAS,
    val cookwareType: CookwareType = CookwareType.CARBON_STEEL_WOK,
) {
    val shortSummary: String
        get() = "${stoveType.label} · ${cookwareType.label}"

    fun toAiContextPrompt(): String =
        "用户当前真实厨房硬件：灶具=${stoveType.label}（${stoveType.aiDesc}）；" +
            "锅具=${cookwareType.label}（${cookwareType.aiDesc}）。" +
            "注意：每一步的火候大小（大火/中火/小火）应严格遵循该菜品本身的烹饪工艺需求，同时结合上述灶具功率与锅具导热特性估算真实烹饪时长与防糊建议。"
}

data class IngredientItem(
    val name: String,
    val amount: String,
    val category: String = "主料",
) {
    fun uniqueKey(recipeId: String): String = "$recipeId::$category::$name"
}

data class CookingStep(
    val index: Int,
    val title: String,
    val instruction: String,
    val durationSeconds: Int,
    val heatLevel: String = "中火",
    val activityType: StepActivityType = StepActivityType.ACTIVE,
    val safetyTip: String = "",
    val videoTimestampSeconds: Int? = null,
    val videoEndTimestampSeconds: Int? = null,
    val imageUrlOrPath: String? = null,
    val actionVisualTag: ActionVisualTag = ActionVisualTag.PREP,
)

data class Recipe(
    val id: String,
    val title: String,
    val summary: String,
    val servings: Int = 2,
    val difficulty: String = "家常",
    val sourceType: RecipeSourceType = RecipeSourceType.BUILTIN,
    val sourceUrl: String = "",
    val bvid: String? = null,
    val cid: Long? = null,
    val coverUrlOrPath: String = "",
    val totalDurationSeconds: Int = 600,
    val ingredients: List<IngredientItem> = emptyList(),
    val steps: List<CookingStep> = emptyList(),
    val createdAtEpochMs: Long = System.currentTimeMillis(),
) {
    val computedTotalSeconds: Int
        get() = steps.sumOf { it.durationSeconds.coerceAtLeast(10) }.takeIf { it > 0 }
            ?: totalDurationSeconds.coerceAtLeast(60)
}

data class BilibiliCandidate(
    val bvid: String,
    val title: String,
    val author: String,
    val durationSeconds: Int,
    val playCount: Long,
    val coverUrl: String,
    val description: String = "",
    val tutorialScore: Int = 0,
    val aiRecommendReason: String = "",
)

data class BilibiliStreamInfo(
    val mp4Url: String,
    val headers: Map<String, String>,
    val qualityCode: Int,
    val cid: Long,
)

enum class LlmProviderPreset(
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
) {
    DEEPSEEK("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
    QWEN("通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus"),
    DOUBAO("火山方舟/豆包", "https://ark.cn-beijing.volces.com/api/v3", "doubao-1-5-pro-32k-250115"),
    OPENAI("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
    CUSTOM("自定义兼容接口", "https://api.openai.com/v1", "gpt-4o-mini"),
}

data class AiSettingsConfig(
    val providerPreset: LlmProviderPreset = LlmProviderPreset.DEEPSEEK,
    val baseUrl: String = LlmProviderPreset.DEEPSEEK.defaultBaseUrl,
    val apiKey: String = DEFAULT_DEEPSEEK_API_KEY,
    val model: String = LlmProviderPreset.DEEPSEEK.defaultModel,
    val enableStreaming: Boolean = true,
    val enableStepImages: Boolean = false,
    val imageBaseUrl: String = "https://api.openai.com/v1",
    val imageApiKey: String = "",
    val imageModel: String = "dall-e-3",
    val enableVoiceControl: Boolean = false,
    val whisperBaseUrl: String = "https://api.openai.com/v1",
    val whisperApiKey: String = "",
    val whisperModel: String = "whisper-1",
) {
    val isChatConfigured: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()

    val isImageConfigured: Boolean
        get() = enableStepImages &&
            imageBaseUrl.isNotBlank() &&
            (imageApiKey.isNotBlank() || apiKey.isNotBlank()) &&
            imageModel.isNotBlank()

    val effectiveImageApiKey: String
        get() = imageApiKey.ifBlank { apiKey }
}

data class CopilotQaTurn(
    val question: String,
    val answer: String,
    val recipeTitle: String,
    val stepTitle: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class CookingHistoryRecord(
    val id: String,
    val recipeTitles: List<String>,
    val completedAtEpochMs: Long,
    val elapsedMinutes: Int,
    val savedParallelSeconds: Int,
    val notes: String = "",
)

data class SavedSpatialAnchorRecord(
    val slotKey: String,
    val anchorUuid: String,
    val label: String,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = -1.05f,
    val yawDeg: Float = 0f,
)
