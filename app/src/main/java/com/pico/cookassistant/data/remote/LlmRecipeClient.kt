package com.pico.cookassistant.data.remote

import android.util.Base64
import com.pico.cookassistant.data.local.RecipeJsonCodec
import com.pico.cookassistant.domain.model.AiSettingsConfig
import com.pico.cookassistant.domain.model.BilibiliCandidate
import com.pico.cookassistant.domain.model.CookingStep
import com.pico.cookassistant.domain.model.KitchenEquipmentProfile
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.domain.model.RecipeSourceType
import java.io.File
import java.net.URLEncoder
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

object LlmRecipeClient {

    /**
     * Distills natural language query into a concise 3~6 character cooking keyword.
     */
    fun refineSearchKeyword(userQuery: String, config: AiSettingsConfig): String {
        val trimmed = userQuery.trim()
        if (!config.isChatConfigured || trimmed.length <= 6) return trimmed
        return runCatching {
            val reply = callChatCompletion(
                config = config,
                systemPrompt = "你是中餐菜名提炼器。把用户的描述提炼为3到6个字的核心菜名关键词，只输出菜名本身，不要标点和解释。",
                userPrompt = trimmed,
                stream = false,
            )
            reply.lines().firstOrNull()?.trim()?.take(10)?.ifBlank { trimmed } ?: trimmed
        }.getOrDefault(trimmed)
    }

    /**
     * Screens Bilibili candidates via LLM to remove mukbang/compilations
     * and attach a <= 15-character AI recommendation reason.
     */
    fun curateBilibiliCandidates(
        dishQuery: String,
        candidates: List<BilibiliCandidate>,
        config: AiSettingsConfig,
    ): List<BilibiliCandidate> {
        if (!config.isChatConfigured || candidates.isEmpty()) return candidates
        return runCatching {
            val listText = candidates.joinToString("\n") { c ->
                "- bvid=${c.bvid} | 标题=${c.title} | UP=${c.author} | 时长=${c.durationSeconds}秒"
            }
            val prompt = """
                用户想学做「$dishQuery」。请从以下B站候选视频中剔除吃播、探店、测评、无教学合集，挑选最适合家庭跟做的1~5个教程，并为每个生成15字以内的推荐理由。
                只输出JSON数组，格式：[{"bvid":"BV...","reason":"15字内推荐理由"}]
                候选列表：
                $listText
            """.trimIndent()
            val raw = callChatCompletion(
                config = config,
                systemPrompt = "你只输出合法的JSON数组，不包含多余解释。",
                userPrompt = prompt,
                stream = false,
            )
            val jsonText = stripMarkdownCodeFence(raw)
            val arr = JSONArray(jsonText)
            val reasonMap = LinkedHashMap<String, String>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val bv = item.optString("bvid").trim()
                val reason = item.optString("reason").trim().take(18)
                if (bv.isNotBlank()) reasonMap[bv] = reason
            }
            if (reasonMap.isEmpty()) return candidates
            val selected = reasonMap.mapNotNull { (bv, reason) ->
                candidates.firstOrNull { it.bvid == bv }?.copy(aiRecommendReason = reason)
            }
            selected.ifEmpty { candidates }
        }.getOrDefault(candidates)
    }

    /**
     * Breaks down Bilibili chapters + sampled subtitles into 5~8 structured steps via LLM:
     * - Strips clickbait titles ("保姆级教程/包教包会") to extract the true dish name & authentic ingredients.
     * - Strictly decouples real-world cooking `durationSeconds` from edited video clip timestamps,
     *   honoring explicit tutorial timings first and calibrating with the user's stove/cookware/heat profile.
     */
    fun extractRecipeFromVideoContext(
        ctx: BilibiliVideoContext,
        config: AiSettingsConfig,
        equipment: KitchenEquipmentProfile = KitchenEquipmentProfile(),
        onStreamingPreview: ((String) -> Unit)? = null,
    ): Recipe {
        if (!config.isChatConfigured) {
            return BilibiliGuideClient.buildFallbackRecipeFromContext(ctx)
        }
        val chaptersBlock = if (ctx.chapters.isEmpty()) {
            "（无章节看点）"
        } else {
            ctx.chapters.joinToString("\n") { (sec, txt) -> "[${sec}s] $txt" }
        }
        val subtitleBlock = if (ctx.sampledSubtitles.isEmpty()) {
            "（无字幕）"
        } else {
            ctx.sampledSubtitles.joinToString("\n") { (sec, txt) -> "[${sec}s] $txt" }
        }
        val descBlock = ctx.description.take(800).ifBlank { "（无简介）" }

        val prompt = """
            请根据以下B站美食教学视频信息，拆解为5~8个适合厨房MR眼镜跟做的结构化菜谱JSON。

            视频原标题：${ctx.title}（视频总播放时长 ${ctx.durationSeconds} 秒，UP主：${ctx.author}）
            视频简介：
            $descBlock
            章节看点：
            $chaptersBlock
            时间轴字幕采样：
            $subtitleBlock

            ${equipment.toAiContextPrompt()}

            【严格规则 — 务必遵守】：
            1. 菜名清洗：title 必须提炼出真实简洁的菜名（例如从「保姆级教程包教包会鱼香肉丝」提炼为「鱼香肉丝」），严禁保留「保姆级」「包教包会」「超下饭」等营销词！
            2. 真实食材提取：ingredients 必须列出这道菜真实需要购买/备齐的具体主料、配料和调料及精确克数/勺数（例如猪里脊肉250g、青椒1个、胡萝卜半根、木耳50g、郫县豆瓣酱1勺等）。严禁把视频标题或「核心主料」当成食材名！如果简介/字幕未写全克数，请结合该菜品的正宗家常配比补全真实合理的克数。
            3. 真实烹饪时长 vs 视频剪辑时长（极其重要！）：
               - videoTimestampSeconds 对应视频画面中的起始秒数（用于视频进度同步，必须严格递增且在 0 到 ${(ctx.durationSeconds - 5).coerceAtLeast(10)} 之间）。
               - durationSeconds 必须是【现实厨房真实操作/烹饪秒数】，绝对禁止直接照搬视频剪辑片段长度（例如视频里快进剪辑只播了17秒炒菜，现实中翻炒往往需要90~180秒）！
               - 若视频简介/字幕明确提到了某步或特定锅具的时间（如「大火蒸8分钟」「小火炖40分钟」），优先遵循教程给出的真实烹饪时间；若视频未提及具体时间，请结合上方「用户当前真实厨房设备（灶具、锅具、火力习惯）」科学估算真实烹饪秒数与最合适的火候（heatLevel）。

            严格返回如下JSON对象（不要输出多余解释）：
            {
              "title": "精简真实菜名",
              "summary": "一句话菜品风味特点",
              "servings": 2,
              "difficulty": "家常",
              "ingredients": [
                {"name": "具体食材名", "amount": "精确克数或勺数", "category": "主料|配料|调料"}
              ],
              "steps": [
                {
                  "index": 0,
                  "title": "10字内步骤标题",
                  "instruction": "清晰可执行操作说明与熟度判断标准",
                  "videoTimestampSeconds": 0,
                  "durationSeconds": 120,
                  "heatLevel": "大火|中大火|中火|中小火|小火|无火备菜",
                  "activityType": "ACTIVE或PASSIVE",
                  "safetyTip": "防溅油/防烫/防糊锅提醒",
                  "actionVisualTag": "PREP|BOIL|STEAM|SIMMER|SAUCE|PLATE|FRY"
                }
              ]
            }
        """.trimIndent()

        val rawJson = callChatCompletion(
            config = config,
            systemPrompt = "你是资深中餐主厨与厨房设备火候专家。你必须把营销视频标题还原为真实菜名与精确食材清单，并严格区分视频剪辑时长与现实厨房真实烹饪计时。只输出严格合法的JSON对象。",
            userPrompt = prompt,
            stream = config.enableStreaming && onStreamingPreview != null,
            onStreamingPreview = onStreamingPreview,
        )
        val parsed = parseRecipeJson(
            rawResponse = rawJson,
            recipeId = "bili_${ctx.bvid}",
            sourceType = RecipeSourceType.BILIBILI,
            sourceUrl = "https://www.bilibili.com/video/${ctx.bvid}",
            bvid = ctx.bvid,
            cid = ctx.cid,
            coverUrlOrPath = ctx.coverUrl,
        )
        return attachStepVideoEndTimestamps(parsed, ctx.durationSeconds)
    }

    /**
     * Generates custom recipe from natural language prompt calibrated to the user's stove/cookware/heat profile.
     */
    fun generateCustomRecipe(
        userPrompt: String,
        config: AiSettingsConfig,
        equipment: KitchenEquipmentProfile = KitchenEquipmentProfile(),
        imageCacheDir: File? = null,
        deferCoverGeneration: Boolean = false,
        onStreamingPreview: ((String) -> Unit)? = null,
    ): Recipe {
        require(config.isChatConfigured) { "请先在「设置」页面填写大模型 Base URL 与 API Key" }
        val prompt = """
            用户需求：「${userPrompt.trim()}」
            ${equipment.toAiContextPrompt()}

            请定制一道食材用量精确、火候与真实计时贴合用户灶具和锅具的结构化菜谱（5~8个步骤）。
            明确区分 ACTIVE（需双手切炒）与 PASSIVE（腌制/上锅蒸/盖盖焖煮，可并行做其他菜）。
            durationSeconds 必须结合用户的灶具和锅具给出真实厨房所需秒数。
            请额外提供一句纯英文的菜品美食摄影提示词 `imagePromptEn`（用于实时AI生图，描述该菜品色泽质感、暗色陶瓷餐盘、自然光与热气，严禁出现任何文字或水印）。
            只输出严格合法的JSON对象：
            {
              "title": "精简菜名",
              "summary": "风味亮点一句话介绍",
              "imagePromptEn": "Overhead studio culinary photograph of ..., dark ceramic plate on charcoal slate, warm rim light, subtle steam, ultra sharp, no text, no watermark",
              "servings": 2,
              "difficulty": "家常",
              "ingredients": [
                {"name": "具体食材名称", "amount": "精确用量(如250g/15ml)", "category": "主料|配料|调料"}
              ],
              "steps": [
                {
                  "index": 0,
                  "title": "简短步骤标题",
                  "instruction": "详细操作步骤与判断熟度标准",
                  "durationSeconds": 120,
                  "heatLevel": "大火|中大火|中火|中小火|小火|无火备菜",
                  "activityType": "ACTIVE|PASSIVE",
                  "safetyTip": "防溅油/防烫/防糊锅安全提示",
                  "actionVisualTag": "PREP|BOIL|STEAM|SIMMER|SAUCE|PLATE|FRY"
                }
              ]
            }
        """.trimIndent()

        val rawJson = callChatCompletion(
            config = config,
            systemPrompt = "你是米其林级家常中餐主厨助手，只输出严格合法的JSON对象，不输出任何Markdown解释。",
            userPrompt = prompt,
            stream = config.enableStreaming && onStreamingPreview != null,
            onStreamingPreview = onStreamingPreview,
        )
        val extractedImagePromptEn = extractOptionalImagePromptEn(rawJson)
        var recipe = parseRecipeJson(
            rawResponse = rawJson,
            recipeId = "ai_${System.currentTimeMillis()}",
            sourceType = RecipeSourceType.AI_GENERATED,
        )

        if (config.isImageConfigured && imageCacheDir != null) {
            recipe = enrichRecipeWithStepImages(recipe, config, imageCacheDir)
        }
        // Always supply an immediate local semantic cover so users don't block 40s waiting on external diffusion
        if (recipe.coverUrlOrPath.isBlank()) {
            recipe = if (deferCoverGeneration) {
                recipe.copy(coverUrlOrPath = fallbackBundledDishCover(recipe.title))
            } else {
                enrichRecipeWithAiGeneratedArt(
                    recipe = recipe,
                    imagePromptEn = extractedImagePromptEn,
                    imageCacheDir = imageCacheDir,
                )
            }
        }
        return recipe
    }

    /**
     * Generates a genuine, text-free AI culinary cover image saved locally in [imageCacheDir]
     * (using zero-key Flux diffusion endpoint) with seamless fallback to curated studio AI covers.
     */
    fun generateOrFallbackAiDishCover(
        dishTitle: String,
        recipeId: String,
        imageCacheDir: File?,
        customPromptEn: String = "",
    ): String {
        if (imageCacheDir != null) {
            val promptEn = buildCleanCulinaryPromptEn(dishTitle, customPromptEn)
            val seed = abs((recipeId + dishTitle).hashCode()) % 999_999
            val outFile = File(imageCacheDir, "${recipeId}_ai_cover.jpg")
            val generated = generatePollinationsImageToFile(promptEn, outFile, seed)
            if (!generated.isNullOrBlank()) return generated
        }
        return fallbackBundledDishCover(dishTitle)
    }

    private fun enrichRecipeWithAiGeneratedArt(
        recipe: Recipe,
        imagePromptEn: String,
        imageCacheDir: File?,
    ): Recipe {
        val coverPath = generateOrFallbackAiDishCover(
            dishTitle = recipe.title,
            recipeId = recipe.id,
            imageCacheDir = imageCacheDir,
            customPromptEn = imagePromptEn,
        )
        // Do NOT copy finished-dish cover onto every cooking step; let steps without bespoke images
        // display clean semantic ActionTagVisualBanner cards.
        return recipe.copy(coverUrlOrPath = coverPath)
    }

    private fun extractOptionalImagePromptEn(rawJson: String): String = runCatching {
        val cleaned = stripMarkdownCodeFence(rawJson)
        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        if (startIdx >= 0 && endIdx > startIdx) {
            JSONObject(cleaned.substring(startIdx, endIdx + 1))
                .optString("imagePromptEn", "")
                .trim()
        } else {
            ""
        }
    }.getOrDefault("")

    private fun buildCleanCulinaryPromptEn(dishTitle: String, customPromptEn: String): String {
        val base = customPromptEn.trim().take(260)
        if (base.length >= 24) {
            return "$base, Michelin editorial food photography, clean composition, no text, no letters, no watermark"
        }
        val translatedHint = translateCommonDishHint(dishTitle)
        return "High-end studio culinary photograph of authentic Chinese home-cooked dish $translatedHint, served in handmade dark matte ceramic bowl on charcoal slate tabletop, soft warm directional rim lighting, delicate rising steam, shallow depth of field, photorealistic, strictly no text, no watermark, no logos"
    }

    private fun translateCommonDishHint(title: String): String = when {
        title.contains("宫保") -> "Kung Pao chicken with roasted peanuts and dried chilies"
        title.contains("鱼香肉丝") -> "Yuxiang shredded pork with wood ear mushrooms and carrot strips"
        title.contains("麻婆豆腐") -> "Sichuan Mapo tofu with crimson chili oil and fresh scallions"
        title.contains("牛腩") || title.contains("炖牛肉") -> "rich braised beef brisket with tomato and golden potatoes in cast iron pot"
        title.contains("排骨") -> "glazed sweet and sour braised pork ribs with toasted sesame"
        title.contains("酸菜鱼") || title.contains("水煮鱼") -> "golden pickled cabbage poached fish slices with chili oil"
        title.contains("土豆丝") -> "crispy golden stir-fried shredded potatoes with chili and scallions"
        title.contains("滑蛋") || title.contains("虾仁") -> "silky scrambled eggs with plump glazed shrimp and chives"
        title.contains("鸡胸") || title.contains("减脂") || title.contains("沙拉") -> "seared herb chicken breast with vibrant roasted vegetables"
        title.contains("红烧肉") -> "caramelized mahogany braised pork belly glistening with glaze"
        title.contains("番茄") && title.contains("蛋") -> "glossy stir-fried tomato and fluffy golden scrambled eggs"
        title.contains("鲈鱼") || title.contains("清蒸") -> "steamed whole sea bass with julienned ginger scallions and light soy glaze"
        title.contains("西兰花") || title.contains("青菜") -> "vibrant emerald garlic stir-fried broccoli florets"
        title.contains("鸡翅") -> "caramelized cola glazed chicken wings with sesame seeds"
        else -> "appetizing gourmet Chinese dish ($title)"
    }

    private fun generatePollinationsImageToFile(
        promptEn: String,
        outFile: File,
        seed: Int,
    ): String? {
        return runCatching {
            val encoded = URLEncoder.encode(promptEn, "UTF-8").replace("+", "%20")
            val url = "https://image.pollinations.ai/prompt/$encoded?width=896&height=504&nologo=true&enhance=false&seed=$seed"
            val bytes = HttpJsonHelper.getBytes(
                url = url,
                maxBytes = 6 * 1024 * 1024,
                connectTimeoutMs = 12_000,
                readTimeoutMs = 40_000,
            )
            if (isValidImageBytes(bytes)) {
                outFile.parentFile?.mkdirs()
                outFile.writeBytes(bytes)
                outFile.absolutePath
            } else {
                null
            }
        }.getOrNull()
    }

    private fun isValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 4096) return false
        val isJpeg = (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xD8
        val isPng = (bytes[0].toInt() and 0xFF) == 0x89 &&
            (bytes[1].toInt() and 0xFF) == 0x50 &&
            (bytes[2].toInt() and 0xFF) == 0x4E &&
            (bytes[3].toInt() and 0xFF) == 0x47
        val isWebp = bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte()
        return isJpeg || isPng || isWebp
    }

    fun fallbackBundledDishCover(dishTitle: String): String = when {
        dishTitle.contains("宫保") || dishTitle.contains("鸡丁") ->
            "asset://recipe_covers/kung_pao_chicken.jpg"
        dishTitle.contains("牛") || dishTitle.contains("排骨") || dishTitle.contains("焖") || dishTitle.contains("炖") ->
            "asset://recipe_covers/braised_beef.jpg"
        dishTitle.contains("豆腐") || dishTitle.contains("麻婆") || dishTitle.contains("水煮") || dishTitle.contains("辣") ->
            "asset://recipe_covers/mapo_tofu.jpg"
        dishTitle.contains("鱼香") || dishTitle.contains("肉丝") || dishTitle.contains("土豆丝") || dishTitle.contains("小炒肉") ->
            "asset://recipe_covers/yuxiang_pork.jpg"
        dishTitle.contains("鱼") || dishTitle.contains("虾") || dishTitle.contains("蒸") ->
            "asset://recipe_covers/steamed_bass.jpg"
        dishTitle.contains("鸡") || dishTitle.contains("红烧") ->
            "asset://recipe_covers/cola_wings.jpg"
        dishTitle.contains("青菜") || dishTitle.contains("西兰花") || dishTitle.contains("素") || dishTitle.contains("蒜") || dishTitle.contains("沙拉") ->
            "asset://recipe_covers/garlic_broccoli.jpg"
        else -> "asset://recipe_covers/tomato_egg.jpg"
    }

    /**
     * Recalibrates an existing recipe's step durations & heat levels for the user's selected stove, cookware & heat style.
     */
    fun recalibrateStepDurationsForEquipment(
        recipe: Recipe,
        equipment: KitchenEquipmentProfile,
        config: AiSettingsConfig,
    ): Recipe {
        require(config.isChatConfigured) { "请先在「设置」中配置大模型 API Key" }
        val stepsText = recipe.steps.joinToString("\n") { s ->
            "index=${s.index} | 标题=${s.title} | 原火候=${s.heatLevel} | 原时长=${s.durationSeconds}秒 | 说明=${s.instruction}"
        }
        val prompt = """
            菜品：《${recipe.title}》（${recipe.servings}人份）
            ${equipment.toAiContextPrompt()}

            以下是当前各步骤信息：
            $stepsText

            请根据用户的灶具、锅具和火力习惯，重新校准每一步的【现实厨房真实烹饪秒数 durationSeconds】、【建议火候 heatLevel】以及简短的【设备火候提示 safetyTip】。
            注意：切菜备料等无火步骤只需合理操作时长；爆炒/煎/蒸/焖炖步骤需按灶具功率与锅具导热特性科学增减时间。
            只输出严格合法的JSON数组，格式：
            [{"index":0,"durationSeconds":120,"heatLevel":"中大火","safetyTip":"可选更新提示"}]
        """.trimIndent()

        val raw = callChatCompletion(
            config = config,
            systemPrompt = "你是中餐灶具与火候校准专家，只输出严格合法的JSON数组，不要多余解释。",
            userPrompt = prompt,
            stream = false,
        )
        val arr = JSONArray(stripMarkdownCodeFence(raw))
        val updates = HashMap<Int, Triple<Int, String, String>>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val idx = obj.optInt("index", -1)
            val dur = obj.optInt("durationSeconds", 0)
            if (idx >= 0 && dur in 15..7200) {
                updates[idx] = Triple(
                    dur,
                    obj.optString("heatLevel", "").trim(),
                    obj.optString("safetyTip", "").trim(),
                )
            }
        }
        if (updates.isEmpty()) return recipe

        val updatedSteps = recipe.steps.mapIndexed { idx, step ->
            val u = updates[idx] ?: updates[step.index]
            if (u != null) {
                step.copy(
                    durationSeconds = u.first,
                    heatLevel = u.second.ifBlank { step.heatLevel },
                    safetyTip = u.third.ifBlank { step.safetyTip },
                )
            } else {
                step
            }
        }
        return recipe.copy(
            steps = updatedSteps,
            totalDurationSeconds = updatedSteps.sumOf { it.durationSeconds },
        )
    }

    /**
     * Converts scraped Xiachufang / Xiaohongshu web page into a structured Recipe calibrated to equipment.
     */
    fun generateRecipeFromWebPage(
        scraped: ScrapedWebRecipePage,
        config: AiSettingsConfig,
        equipment: KitchenEquipmentProfile = KitchenEquipmentProfile(),
        onStreamingPreview: ((String) -> Unit)? = null,
    ): Recipe {
        if (!config.isChatConfigured) {
            return WebRecipeParser.buildFallbackRecipe(scraped)
        }
        val prompt = """
            请将以下来自「${scraped.platformLabel}」的图文食谱内容提炼为5~8步结构化厨房跟做JSON：
            ${scraped.plainTextExcerpt}

            ${equipment.toAiContextPrompt()}
            要求：
            1. 提炼简洁真实菜名与完整精确的食材克数清单（主料/配料/调料）。
            2. durationSeconds 必须为结合用户灶具和锅具的真实厨房操作/烹饪秒数。
            只输出严格合法的JSON对象（包含 title, summary, servings, difficulty, ingredients[name,amount,category], steps[index,title,instruction,durationSeconds,heatLevel,activityType,safetyTip,actionVisualTag]）。
        """.trimIndent()
        return runCatching {
            val raw = callChatCompletion(
                config = config,
                systemPrompt = "你是食谱结构化提炼专家，只输出严格合法的JSON对象。",
                userPrompt = prompt,
                stream = config.enableStreaming && onStreamingPreview != null,
                onStreamingPreview = onStreamingPreview,
            )
            parseRecipeJson(
                rawResponse = raw,
                recipeId = "web_${System.currentTimeMillis()}",
                sourceType = RecipeSourceType.WEB_LINK,
                sourceUrl = scraped.finalUrl,
                coverUrlOrPath = scraped.coverImageUrl,
            )
        }.getOrElse {
            WebRecipeParser.buildFallbackRecipe(scraped)
        }
    }

    /**
     * In-Step AI Chef context-aware cooking Q&A (equipment-aware).
     */
    fun askInStepCopilot(
        recipe: Recipe,
        currentStep: CookingStep,
        question: String,
        config: AiSettingsConfig,
        equipment: KitchenEquipmentProfile = KitchenEquipmentProfile(),
        onStreamingPreview: ((String) -> Unit)? = null,
    ): String {
        val cleanQ = question.trim()
        if (!config.isChatConfigured) {
            return buildLocalOfflineCopilotAnswer(recipe, currentStep, cleanQ)
        }
        val ingSummary = recipe.ingredients.joinToString("、") { "${it.name}(${it.amount})" }
        val prompt = """
            当前正在做：《${recipe.title}》
            ${equipment.toAiContextPrompt()}
            食材清单：$ingSummary
            当前所处第 ${currentStep.index + 1}/${recipe.steps.size} 步：「${currentStep.title}」（火候：${currentStep.heatLevel}，计时：${currentStep.durationSeconds}秒）
            步骤详情：${currentStep.instruction}
            用户提问：$cleanQ

            请用80字以内直接给出最实用的厨房应急解答、火候调整或替代方案，语气简洁干脆，适合头显一眼扫读！
        """.trimIndent()
        return callChatCompletion(
            config = config,
            systemPrompt = "你是站在用户灶台旁边的资深中餐主厨助手，回答简明扼要、直接给可落地的补救或火候方案。",
            userPrompt = prompt,
            stream = config.enableStreaming && onStreamingPreview != null,
            onStreamingPreview = onStreamingPreview,
        ).trim()
    }

    private fun buildLocalOfflineCopilotAnswer(
        recipe: Recipe,
        step: CookingStep,
        question: String,
    ): String = when {
        question.contains("料酒") ->
            "无料酒可用：葱姜水（姜丝+葱段抓揉泡温水）+ 少许啤酒或几滴白醋/柠檬汁去腥，风味同样清爽。"
        question.contains("盐") || question.contains("咸") || question.contains("糖色") ->
            "偏咸可加少许温水/番茄/土豆块吸盐，或补2g白糖柔和咸度；糖色若发苦发黑请立即倒掉重炒。"
        question.contains("粘锅") || question.contains("糊") ->
            "立即转最小火或短暂离火降温，沿锅边淋入两勺温水轻轻推铲锅底，切勿把焦黑锅巴翻混进菜里。"
        else ->
            "针对《${recipe.title}》当前「${step.title}」（建议${step.heatLevel}）：${step.safetyTip.ifBlank { "保持中小火稳步操作。" }}"
    }

    /**
     * Parses LLM JSON response (with or without ```json Markdown code fences) into a validated [Recipe].
     */
    fun parseRecipeJson(
        rawResponse: String,
        recipeId: String = "ai_${System.currentTimeMillis()}",
        sourceType: RecipeSourceType = RecipeSourceType.AI_GENERATED,
        sourceUrl: String = "",
        bvid: String? = null,
        cid: Long? = null,
        coverUrlOrPath: String = "",
    ): Recipe {
        val cleaned = stripMarkdownCodeFence(rawResponse)
        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        require(startIdx >= 0 && endIdx > startIdx) { "大模型返回内容未包含有效 JSON 对象" }
        val jsonSlice = cleaned.substring(startIdx, endIdx + 1)
        val obj = JSONObject(jsonSlice)
        obj.put("id", recipeId)
        obj.put("sourceType", sourceType.name)
        if (sourceUrl.isNotBlank()) obj.put("sourceUrl", sourceUrl)
        if (!bvid.isNullOrBlank()) obj.put("bvid", bvid)
        if (cid != null) obj.put("cid", cid)
        if (coverUrlOrPath.isNotBlank() && obj.optString("coverUrlOrPath").isBlank()) {
            obj.put("coverUrlOrPath", coverUrlOrPath)
        }
        val decoded = RecipeJsonCodec.decodeRecipe(obj)
        require(decoded.steps.isNotEmpty()) { "解析出的菜谱步骤为空" }

        var lastTs = -1
        val normalizedSteps = decoded.steps.mapIndexed { index, step ->
            val fixedTs = step.videoTimestampSeconds?.let { ts ->
                val clamped = if (ts <= lastTs) lastTs + 10 else ts
                lastTs = clamped
                clamped
            }
            step.copy(index = index, videoTimestampSeconds = fixedTs)
        }
        return decoded.copy(
            steps = normalizedSteps,
            totalDurationSeconds = normalizedSteps.sumOf { it.durationSeconds },
        )
    }

    fun stripMarkdownCodeFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.contains("```")) return trimmed
        val fenceRegex = Regex("```(?:json|JSON)?\\s*([\\s\\S]*?)```")
        return fenceRegex.find(trimmed)?.groupValues?.getOrNull(1)?.trim() ?: trimmed
    }

    private fun attachStepVideoEndTimestamps(recipe: Recipe, totalVideoSeconds: Int): Recipe {
        val updated = recipe.steps.mapIndexed { idx, step ->
            val start = step.videoTimestampSeconds ?: return@mapIndexed step
            val nextStart = recipe.steps.getOrNull(idx + 1)?.videoTimestampSeconds ?: totalVideoSeconds
            step.copy(videoEndTimestampSeconds = nextStart.coerceAtLeast(start + 8))
        }
        return recipe.copy(steps = updated)
    }

    private fun enrichRecipeWithStepImages(
        recipe: Recipe,
        config: AiSettingsConfig,
        imageCacheDir: File,
    ): Recipe {
        val endpoint = "${config.imageBaseUrl.trimEnd('/')}/images/generations"
        val headers = mapOf("Authorization" to "Bearer ${config.effectiveImageApiKey}")
        var firstSavedPath = recipe.coverUrlOrPath

        val updatedSteps = recipe.steps.mapIndexed { idx, step ->
            if (idx >= 4) return@mapIndexed step
            val savedPath = runCatching {
                val imgPrompt =
                    "Realistic top-down Chinese home kitchen cooking photography, dish: ${recipe.title}, step: ${step.title}, ${step.instruction.take(50)}, natural warm kitchen lighting, high detail, no text watermark"
                val body = JSONObject()
                    .put("model", config.imageModel)
                    .put("prompt", imgPrompt)
                    .put("n", 1)
                    .put("size", "1024x1024")
                    .toString()
                val resp = HttpJsonHelper.postJson(endpoint, body, headers = headers)
                val dataObj = JSONObject(resp).optJSONArray("data")?.optJSONObject(0)
                    ?: return@runCatching null
                val outFile = File(imageCacheDir, "${recipe.id}_step_$idx.png")
                val b64 = dataObj.optString("b64_json")
                val url = dataObj.optString("url")
                when {
                    b64.isNotBlank() -> {
                        val bytes = Base64.decode(b64, Base64.DEFAULT)
                        outFile.writeBytes(bytes)
                        outFile.absolutePath
                    }
                    url.startsWith("http") -> {
                        val bytes = HttpJsonHelper.getBytes(url)
                        outFile.writeBytes(bytes)
                        outFile.absolutePath
                    }
                    else -> null
                }
            }.getOrNull()

            if (!savedPath.isNullOrBlank()) {
                if (firstSavedPath.isBlank()) firstSavedPath = savedPath
                step.copy(imageUrlOrPath = savedPath)
            } else {
                step
            }
        }
        return recipe.copy(coverUrlOrPath = firstSavedPath, steps = updatedSteps)
    }

    private fun callChatCompletion(
        config: AiSettingsConfig,
        systemPrompt: String,
        userPrompt: String,
        stream: Boolean,
        onStreamingPreview: ((String) -> Unit)? = null,
    ): String {
        val endpoint = "${config.baseUrl.trimEnd('/')}/chat/completions"
        val headers = mapOf("Authorization" to "Bearer ${config.apiKey}")
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", systemPrompt))
            .put(JSONObject().put("role", "user").put("content", userPrompt))

        val payload = JSONObject()
            .put("model", config.model)
            .put("messages", messages)
            .put("temperature", 0.35)
            .put("stream", stream)

        if (!stream) {
            val raw = HttpJsonHelper.postJson(endpoint, payload.toString(), headers = headers)
            return extractMessageContentFromResponse(raw)
        }

        val accumulated = StringBuilder()
        return try {
            HttpJsonHelper.postSseStream(
                url = endpoint,
                jsonBody = payload.toString(),
                headers = headers,
            ) { chunkJson ->
                val root = runCatching { JSONObject(chunkJson) }.getOrNull() ?: return@postSseStream
                val choices = root.optJSONArray("choices")
                val first = choices?.optJSONObject(0)
                val deltaContent = first?.optJSONObject("delta")?.optString("content").orEmpty()
                val fullMessageContent = first?.optJSONObject("message")?.optString("content").orEmpty()
                when {
                    deltaContent.isNotEmpty() -> {
                        accumulated.append(deltaContent)
                        onStreamingPreview?.invoke(accumulated.toString())
                    }
                    fullMessageContent.isNotEmpty() -> {
                        accumulated.append(fullMessageContent)
                        onStreamingPreview?.invoke(accumulated.toString())
                    }
                }
            }
            if (accumulated.isNotEmpty()) {
                accumulated.toString()
            } else {
                payload.put("stream", false)
                extractMessageContentFromResponse(
                    HttpJsonHelper.postJson(endpoint, payload.toString(), headers = headers),
                )
            }
        } catch (_: Throwable) {
            payload.put("stream", false)
            extractMessageContentFromResponse(
                HttpJsonHelper.postJson(endpoint, payload.toString(), headers = headers),
            )
        }
    }

    private fun extractMessageContentFromResponse(raw: String): String {
        val root = JSONObject(raw)
        val choice = root.optJSONArray("choices")?.optJSONObject(0)
            ?: throw IllegalStateException("大模型响应缺少 choices 字段")
        return choice.optJSONObject("message")?.optString("content").orEmpty()
    }
}
