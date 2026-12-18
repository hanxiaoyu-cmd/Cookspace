package com.pico.cookassistant.data.local

import android.content.Context
import com.pico.cookassistant.domain.model.ActionVisualTag
import com.pico.cookassistant.domain.model.AiSettingsConfig
import com.pico.cookassistant.domain.model.CookingHistoryRecord
import com.pico.cookassistant.domain.model.CookingStep
import com.pico.cookassistant.domain.model.CookwareType
import com.pico.cookassistant.domain.model.DEFAULT_DEEPSEEK_API_KEY
import com.pico.cookassistant.domain.model.IngredientItem
import com.pico.cookassistant.domain.model.KitchenEquipmentProfile
import com.pico.cookassistant.domain.model.LlmProviderPreset
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.domain.model.RecipeSourceType
import com.pico.cookassistant.domain.model.SavedSpatialAnchorRecord
import com.pico.cookassistant.domain.model.StepActivityType
import com.pico.cookassistant.domain.model.StoveType
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

object RecipeJsonCodec {
    fun encodeRecipes(recipes: List<Recipe>): String {
        val arr = JSONArray()
        recipes.forEach { arr.put(encodeRecipe(it)) }
        return arr.toString(2)
    }

    fun decodeRecipes(rawJson: String): List<Recipe> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(decodeRecipe(obj))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeRecipe(recipe: Recipe): JSONObject {
        val obj = JSONObject()
        obj.put("id", recipe.id)
        obj.put("title", recipe.title)
        obj.put("summary", recipe.summary)
        obj.put("servings", recipe.servings)
        obj.put("difficulty", recipe.difficulty)
        obj.put("sourceType", recipe.sourceType.name)
        obj.put("sourceUrl", recipe.sourceUrl)
        if (!recipe.bvid.isNullOrBlank()) obj.put("bvid", recipe.bvid)
        if (recipe.cid != null) obj.put("cid", recipe.cid)
        obj.put("coverUrlOrPath", recipe.coverUrlOrPath)
        obj.put("totalDurationSeconds", recipe.totalDurationSeconds)
        obj.put("createdAtEpochMs", recipe.createdAtEpochMs)

        val ingArr = JSONArray()
        recipe.ingredients.forEach { ing ->
            ingArr.put(
                JSONObject()
                    .put("name", ing.name)
                    .put("amount", ing.amount)
                    .put("category", ing.category),
            )
        }
        obj.put("ingredients", ingArr)

        val stepsArr = JSONArray()
        recipe.steps.forEach { step ->
            val s = JSONObject()
                .put("index", step.index)
                .put("title", step.title)
                .put("instruction", step.instruction)
                .put("durationSeconds", step.durationSeconds)
                .put("heatLevel", step.heatLevel)
                .put("activityType", step.activityType.name)
                .put("safetyTip", step.safetyTip)
                .put("actionVisualTag", step.actionVisualTag.name)
            if (step.videoTimestampSeconds != null) {
                s.put("videoTimestampSeconds", step.videoTimestampSeconds)
            }
            if (step.videoEndTimestampSeconds != null) {
                s.put("videoEndTimestampSeconds", step.videoEndTimestampSeconds)
            }
            if (!step.imageUrlOrPath.isNullOrBlank()) {
                s.put("imageUrlOrPath", step.imageUrlOrPath)
            }
            stepsArr.put(s)
        }
        obj.put("steps", stepsArr)
        return obj
    }

    fun decodeRecipe(obj: JSONObject): Recipe {
        val ingredients = buildList {
            val arr = obj.optJSONArray("ingredients") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val name = item.optString("name").trim()
                if (name.isEmpty()) continue
                add(
                    IngredientItem(
                        name = name,
                        amount = item.optString("amount", "适量").ifBlank { "适量" },
                        category = item.optString("category", "主料").ifBlank { "主料" },
                    ),
                )
            }
        }
        val steps = buildList {
            val arr = obj.optJSONArray("steps") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val activityRaw = item.optString("activityType", "ACTIVE").uppercase()
                val tagRaw = item.optString("actionVisualTag", "PREP").uppercase()
                val ts = if (item.has("videoTimestampSeconds") && !item.isNull("videoTimestampSeconds")) {
                    item.optInt("videoTimestampSeconds")
                } else {
                    null
                }
                val endTs = if (item.has("videoEndTimestampSeconds") && !item.isNull("videoEndTimestampSeconds")) {
                    item.optInt("videoEndTimestampSeconds")
                } else {
                    null
                }
                add(
                    CookingStep(
                        index = item.optInt("index", i),
                        title = item.optString("title", "步骤 ${i + 1}").ifBlank { "步骤 ${i + 1}" },
                        instruction = item.optString("instruction", ""),
                        durationSeconds = item.optInt("durationSeconds", 90).coerceIn(10, 7200),
                        heatLevel = item.optString("heatLevel", "中火").ifBlank { "中火" },
                        activityType = runCatching { StepActivityType.valueOf(activityRaw) }
                            .getOrDefault(StepActivityType.ACTIVE),
                        safetyTip = item.optString("safetyTip", ""),
                        videoTimestampSeconds = ts,
                        videoEndTimestampSeconds = endTs,
                        imageUrlOrPath = item.optString("imageUrlOrPath").takeIf { it.isNotBlank() },
                        actionVisualTag = runCatching { ActionVisualTag.valueOf(tagRaw) }
                            .getOrDefault(inferActionVisualTag(item.optString("title") + item.optString("instruction"))),
                    ),
                )
            }
        }
        val sourceRaw = obj.optString("sourceType", "AI_GENERATED").uppercase()
        return Recipe(
            id = obj.optString("id").ifBlank { "recipe_${System.currentTimeMillis()}" },
            title = obj.optString("title", "未命名菜谱").ifBlank { "未命名菜谱" },
            summary = obj.optString("summary", "空间智能结构化菜谱"),
            servings = obj.optInt("servings", 2).coerceIn(1, 20),
            difficulty = obj.optString("difficulty", "家常").ifBlank { "家常" },
            sourceType = runCatching { RecipeSourceType.valueOf(sourceRaw) }
                .getOrDefault(RecipeSourceType.AI_GENERATED),
            sourceUrl = obj.optString("sourceUrl", ""),
            bvid = obj.optString("bvid").takeIf { it.isNotBlank() },
            cid = if (obj.has("cid") && !obj.isNull("cid")) obj.optLong("cid") else null,
            coverUrlOrPath = obj.optString("coverUrlOrPath", ""),
            totalDurationSeconds = obj.optInt(
                "totalDurationSeconds",
                steps.sumOf { it.durationSeconds }.coerceAtLeast(120),
            ),
            ingredients = ingredients,
            steps = steps,
            createdAtEpochMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis()),
        )
    }

    fun inferActionVisualTag(text: String): ActionVisualTag {
        return when {
            text.contains("蒸") -> ActionVisualTag.STEAM
            text.contains("焯") || text.contains("煮沸") || text.contains("滚水") -> ActionVisualTag.BOIL
            text.contains("焖") || text.contains("炖") || text.contains("煨") -> ActionVisualTag.SIMMER
            text.contains("收汁") || text.contains("勾芡") || text.contains("水淀粉") -> ActionVisualTag.SAUCE
            text.contains("装盘") || text.contains("出锅") || text.contains("泼油") || text.contains("撒葱") -> ActionVisualTag.PLATE
            text.contains("炒") || text.contains("煎") || text.contains("爆香") || text.contains("滑油") -> ActionVisualTag.FRY
            else -> ActionVisualTag.PREP
        }
    }

    fun encodeHistory(records: List<CookingHistoryRecord>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            val titles = JSONArray()
            rec.recipeTitles.forEach { titles.put(it) }
            arr.put(
                JSONObject()
                    .put("id", rec.id)
                    .put("recipeTitles", titles)
                    .put("completedAtEpochMs", rec.completedAtEpochMs)
                    .put("elapsedMinutes", rec.elapsedMinutes)
                    .put("savedParallelSeconds", rec.savedParallelSeconds)
                    .put("notes", rec.notes),
            )
        }
        return arr.toString(2)
    }

    fun decodeHistory(rawJson: String): List<CookingHistoryRecord> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val tArr = obj.optJSONArray("recipeTitles") ?: JSONArray()
                    val titles = buildList {
                        for (j in 0 until tArr.length()) {
                            val t = tArr.optString(j)
                            if (t.isNotBlank()) add(t)
                        }
                    }
                    add(
                        CookingHistoryRecord(
                            id = obj.optString("id", "hist_$i"),
                            recipeTitles = titles,
                            completedAtEpochMs = obj.optLong("completedAtEpochMs", 0L),
                            elapsedMinutes = obj.optInt("elapsedMinutes", 10),
                            savedParallelSeconds = obj.optInt("savedParallelSeconds", 0),
                            notes = obj.optString("notes", ""),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeSpatialAnchors(records: List<SavedSpatialAnchorRecord>): String {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(
                JSONObject()
                    .put("slotKey", rec.slotKey)
                    .put("anchorUuid", rec.anchorUuid)
                    .put("label", rec.label)
                    .put("posX", rec.posX.toDouble())
                    .put("posY", rec.posY.toDouble())
                    .put("posZ", rec.posZ.toDouble())
                    .put("yawDeg", rec.yawDeg.toDouble()),
            )
        }
        return arr.toString(2)
    }

    fun decodeSpatialAnchors(rawJson: String): List<SavedSpatialAnchorRecord> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uuid = obj.optString("anchorUuid")
                    val slot = obj.optString("slotKey")
                    if (uuid.isBlank() || slot.isBlank()) continue
                    add(
                        SavedSpatialAnchorRecord(
                            slotKey = slot,
                            anchorUuid = uuid,
                            label = obj.optString("label", slot),
                            posX = obj.optDouble("posX", 0.0).toFloat(),
                            posY = obj.optDouble("posY", 0.0).toFloat(),
                            posZ = obj.optDouble("posZ", -1.05).toFloat(),
                            yawDeg = obj.optDouble("yawDeg", 0.0).toFloat(),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

class LocalRecipeStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("cook_assistant_prefs", Context.MODE_PRIVATE)
    private val recipesFile = File(appContext.filesDir, "saved_recipes.json")
    private val historyFile = File(appContext.filesDir, "cooking_history.json")
    private val anchorsFile = File(appContext.filesDir, "spatial_anchors.json")
    val imageCacheDir: File = File(appContext.filesDir, "recipe_images").apply { mkdirs() }

    @Synchronized
    fun loadCustomRecipes(): List<Recipe> {
        if (!recipesFile.exists()) return emptyList()
        return runCatching { RecipeJsonCodec.decodeRecipes(recipesFile.readText(Charsets.UTF_8)) }
            .getOrDefault(emptyList())
    }

    @Synchronized
    fun saveCustomRecipes(recipes: List<Recipe>) {
        val customOnly = recipes.filter {
            it.sourceType != RecipeSourceType.BUILTIN && it.id !in SampleRecipes.builtinIds
        }
        runCatching {
            recipesFile.writeText(RecipeJsonCodec.encodeRecipes(customOnly), Charsets.UTF_8)
        }
    }

    fun loadAiSettings(): AiSettingsConfig {
        val presetName = prefs.getString("provider_preset", LlmProviderPreset.DEEPSEEK.name)
            ?: LlmProviderPreset.DEEPSEEK.name
        val preset = runCatching { LlmProviderPreset.valueOf(presetName) }
            .getOrDefault(LlmProviderPreset.DEEPSEEK)
        val storedKey = prefs.getString("api_key", "")?.trim().orEmpty()
        // Optional default key fallback when none is saved yet (empty by default for open handover)
        val effectiveKey = if (storedKey.isBlank() && preset == LlmProviderPreset.DEEPSEEK) {
            DEFAULT_DEEPSEEK_API_KEY
        } else {
            storedKey
        }
        return AiSettingsConfig(
            providerPreset = preset,
            baseUrl = prefs.getString("base_url", preset.defaultBaseUrl) ?: preset.defaultBaseUrl,
            apiKey = effectiveKey,
            model = prefs.getString("model", preset.defaultModel) ?: preset.defaultModel,
            enableStreaming = true,
            enableStepImages = prefs.getBoolean("enable_step_images", false),
            imageBaseUrl = prefs.getString("image_base_url", "https://api.openai.com/v1")
                ?: "https://api.openai.com/v1",
            imageApiKey = prefs.getString("image_api_key", "") ?: "",
            imageModel = prefs.getString("image_model", "dall-e-3") ?: "dall-e-3",
            enableVoiceControl = prefs.getBoolean("enable_voice_control", false),
            whisperBaseUrl = prefs.getString("whisper_base_url", "https://api.openai.com/v1")
                ?: "https://api.openai.com/v1",
            whisperApiKey = prefs.getString("whisper_api_key", "") ?: "",
            whisperModel = prefs.getString("whisper_model", "whisper-1") ?: "whisper-1",
        )
    }

    fun saveAiSettings(config: AiSettingsConfig) {
        prefs.edit()
            .putString("provider_preset", config.providerPreset.name)
            .putString("base_url", config.baseUrl.trim())
            .putString("api_key", config.apiKey.trim())
            .putString("model", config.model.trim())
            .putBoolean("enable_streaming", true)
            .putBoolean("enable_step_images", config.enableStepImages)
            .putString("image_base_url", config.imageBaseUrl.trim())
            .putString("image_api_key", config.imageApiKey.trim())
            .putString("image_model", config.imageModel.trim())
            .putBoolean("enable_voice_control", config.enableVoiceControl)
            .putString("whisper_base_url", config.whisperBaseUrl.trim())
            .putString("whisper_api_key", config.whisperApiKey.trim())
            .putString("whisper_model", config.whisperModel.trim())
            .apply()
    }

    fun loadEquipmentProfile(): KitchenEquipmentProfile {
        val stove = runCatching {
            StoveType.valueOf(prefs.getString("equip_stove", StoveType.GAS.name) ?: StoveType.GAS.name)
        }.getOrDefault(StoveType.GAS)
        val cookware = runCatching {
            CookwareType.valueOf(
                prefs.getString("equip_cookware", CookwareType.CARBON_STEEL_WOK.name)
                    ?: CookwareType.CARBON_STEEL_WOK.name,
            )
        }.getOrDefault(CookwareType.CARBON_STEEL_WOK)
        return KitchenEquipmentProfile(stoveType = stove, cookwareType = cookware)
    }

    fun saveEquipmentProfile(profile: KitchenEquipmentProfile) {
        prefs.edit()
            .putString("equip_stove", profile.stoveType.name)
            .putString("equip_cookware", profile.cookwareType.name)
            .apply()
    }

    fun loadSelectedRecipeIds(): List<String> {
        // One-time clean reset for v2 menu list so old pre-populated multi-select residue doesn't linger
        if (!prefs.getBoolean("selected_menu_v2_clean", false)) {
            prefs.edit()
                .putBoolean("selected_menu_v2_clean", true)
                .putString("selected_recipe_ids_csv", "")
                .apply()
            return emptyList()
        }
        val raw = prefs.getString("selected_recipe_ids_csv", "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun saveSelectedRecipeIds(ids: List<String>) {
        prefs.edit()
            .putString("selected_recipe_ids_csv", ids.joinToString(","))
            .apply()
    }

    fun loadSoundEnabled(): Boolean = prefs.getBoolean("alert_sound_enabled", true)

    fun saveSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("alert_sound_enabled", enabled).apply()
    }

    fun loadHasSeenMrGestureGuide(): Boolean = prefs.getBoolean("has_seen_mr_gesture_guide", false)

    fun saveHasSeenMrGestureGuide(seen: Boolean) {
        prefs.edit().putBoolean("has_seen_mr_gesture_guide", seen).apply()
    }

    fun loadHasCompletedAppOnboarding(): Boolean =
        prefs.getBoolean("has_completed_app_onboarding_v1", false)

    fun saveHasCompletedAppOnboarding(completed: Boolean) {
        prefs.edit().putBoolean("has_completed_app_onboarding_v1", completed).apply()
    }

    fun loadMrSavedPosesRaw(): String = prefs.getString("mr_saved_poses_json", "").orEmpty()

    fun saveMrSavedPosesRaw(json: String) {
        prefs.edit().putString("mr_saved_poses_json", json).apply()
    }

    fun loadCheckedPrepItems(): Set<String> =
        prefs.getStringSet("checked_prep_items", emptySet())?.toSet() ?: emptySet()

    fun saveCheckedPrepItems(keys: Set<String>) {
        prefs.edit().putStringSet("checked_prep_items", keys.toSet()).apply()
    }

    @Synchronized
    fun loadCookingHistory(): List<CookingHistoryRecord> {
        if (!historyFile.exists()) return emptyList()
        return runCatching { RecipeJsonCodec.decodeHistory(historyFile.readText(Charsets.UTF_8)) }
            .getOrDefault(emptyList())
    }

    @Synchronized
    fun saveCookingHistory(records: List<CookingHistoryRecord>) {
        runCatching {
            historyFile.writeText(RecipeJsonCodec.encodeHistory(records.take(50)), Charsets.UTF_8)
        }
    }

    @Synchronized
    fun loadSpatialAnchors(): List<SavedSpatialAnchorRecord> {
        if (!anchorsFile.exists()) return emptyList()
        return runCatching { RecipeJsonCodec.decodeSpatialAnchors(anchorsFile.readText(Charsets.UTF_8)) }
            .getOrDefault(emptyList())
    }

    @Synchronized
    fun saveSpatialAnchors(records: List<SavedSpatialAnchorRecord>) {
        runCatching {
            anchorsFile.writeText(RecipeJsonCodec.encodeSpatialAnchors(records), Charsets.UTF_8)
        }
    }
}
