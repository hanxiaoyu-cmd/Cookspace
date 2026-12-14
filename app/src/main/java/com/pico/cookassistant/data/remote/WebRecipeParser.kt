package com.pico.cookassistant.data.remote

import com.pico.cookassistant.data.local.RecipeJsonCodec
import com.pico.cookassistant.domain.model.CookingStep
import com.pico.cookassistant.domain.model.IngredientItem
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.domain.model.RecipeSourceType
import com.pico.cookassistant.domain.model.StepActivityType
import org.json.JSONArray
import org.json.JSONObject

data class ScrapedWebRecipePage(
    val finalUrl: String,
    val platformLabel: String,
    val title: String,
    val coverImageUrl: String,
    val extractedIngredients: List<IngredientItem>,
    val extractedStepTexts: List<String>,
    val plainTextExcerpt: String,
)

/**
 * Phase 3: Public图文菜谱链接解析器（支持下厨房 xiachufang.com、小红书 xiaohongshu.com / xhslink.com 及通用食谱网页）。
 */
object WebRecipeParser {
    private val URL_REGEX = Regex("(https?://[^\\s\"'<>]+)")
    private val JSON_LD_REGEX =
        Regex("<script[^>]*type=[\"']application/ld\\+json[\"'][^>]*>([\\s\\S]*?)</script>", RegexOption.IGNORE_CASE)
    private val META_OG_TITLE =
        Regex("<meta[^>]*property=[\"']og:title[\"'][^>]*content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
    private val META_OG_IMAGE =
        Regex("<meta[^>]*property=[\"']og:image[\"'][^>]*content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
    private val META_OG_DESC =
        Regex("<meta[^>]*property=[\"']og:description[\"'][^>]*content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
    private val TITLE_TAG_REGEX = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
    private val SCRIPT_STYLE_REGEX = Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE)
    private val HTML_TAG_REGEX = Regex("<[^>]+>")

    fun extractFirstNonBilibiliUrl(input: String): String? {
        val url = URL_REGEX.find(input)?.groupValues?.getOrNull(1) ?: return null
        val lower = url.lowercase()
        if (lower.contains("bilibili.com") || lower.contains("b23.tv")) return null
        return url
    }

    fun detectPlatformLabel(url: String): String {
        val lower = url.lowercase()
        return when {
            lower.contains("xiachufang.com") -> "下厨房图文食谱"
            lower.contains("xiaohongshu.com") || lower.contains("xhslink.com") -> "小红书图文食谱"
            else -> "网页图文食谱"
        }
    }

    fun fetchAndScrape(rawUrl: String): ScrapedWebRecipePage {
        val resolvedUrl = runCatching { HttpJsonHelper.resolveFinalUrl(rawUrl) }.getOrDefault(rawUrl)
        val html = HttpJsonHelper.getText(resolvedUrl)
        return parseHtmlToScrapedPage(resolvedUrl, html)
    }

    fun parseHtmlToScrapedPage(finalUrl: String, html: String): ScrapedWebRecipePage {
        val platform = detectPlatformLabel(finalUrl)
        var title = META_OG_TITLE.find(html)?.groupValues?.getOrNull(1).orEmpty()
        if (title.isBlank()) {
            title = TITLE_TAG_REGEX.find(html)?.groupValues?.getOrNull(1).orEmpty()
        }
        title = cleanHtmlEntities(title)
            .replace(Regex("_下厨房.*|- 小红书.*"), "")
            .trim()
            .ifBlank { "精选图文菜谱" }

        var coverUrl = META_OG_IMAGE.find(html)?.groupValues?.getOrNull(1).orEmpty()
        if (coverUrl.startsWith("//")) coverUrl = "https:$coverUrl"
        val ogDesc = cleanHtmlEntities(META_OG_DESC.find(html)?.groupValues?.getOrNull(1).orEmpty())

        val ingredients = mutableListOf<IngredientItem>()
        val stepTexts = mutableListOf<String>()

        // Parse JSON-LD Recipe schema (used by Xiachufang and most recipe sites)
        JSON_LD_REGEX.findAll(html).forEach { match ->
            val rawJson = match.groupValues[1].trim()
            runCatching {
                val candidates = mutableListOf<JSONObject>()
                if (rawJson.startsWith("[")) {
                    val arr = JSONArray(rawJson)
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { candidates.add(it) }
                    }
                } else {
                    candidates.add(JSONObject(rawJson))
                }
                candidates.forEach { obj ->
                    if (obj.optString("@type").contains("Recipe", ignoreCase = true)) {
                        val schemaName = obj.optString("name").trim()
                        if (schemaName.isNotBlank()) title = cleanHtmlEntities(schemaName)
                        val schemaImg = obj.optString("image").trim()
                        if (coverUrl.isBlank() && schemaImg.startsWith("http")) coverUrl = schemaImg

                        val ingArr = obj.optJSONArray("recipeIngredient")
                        if (ingArr != null) {
                            for (i in 0 until ingArr.length()) {
                                val line = cleanHtmlEntities(ingArr.optString(i)).trim()
                                if (line.isNotBlank()) {
                                    val parts = line.split(Regex("\\s+"), limit = 2)
                                    ingredients.add(
                                        IngredientItem(
                                            name = parts[0],
                                            amount = parts.getOrElse(1) { "适量" },
                                            category = "主料",
                                        ),
                                    )
                                }
                            }
                        }
                        val instArr = obj.optJSONArray("recipeInstructions")
                        if (instArr != null) {
                            for (i in 0 until instArr.length()) {
                                val elem = instArr.opt(i)
                                val txt = when (elem) {
                                    is JSONObject -> elem.optString("text")
                                    is String -> elem
                                    else -> ""
                                }
                                val cleaned = cleanHtmlEntities(txt).trim()
                                if (cleaned.length >= 4) stepTexts.add(cleaned)
                            }
                        }
                    }
                }
            }
        }

        val strippedBody = cleanHtmlEntities(
            HTML_TAG_REGEX.replace(SCRIPT_STYLE_REGEX.replace(html, "\n"), "\n"),
        ).lines()
            .map { it.trim() }
            .filter { it.length in 3..160 }
            .distinct()
            .take(90)
            .joinToString("\n")

        val combinedExcerpt = buildString {
            appendLine("标题: $title")
            if (ogDesc.isNotBlank()) appendLine("摘要: $ogDesc")
            if (ingredients.isNotEmpty()) {
                appendLine("食材: " + ingredients.joinToString("、") { "${it.name}${it.amount}" })
            }
            if (stepTexts.isNotEmpty()) {
                appendLine("步骤原文:")
                stepTexts.forEachIndexed { idx, s -> appendLine("${idx + 1}. $s") }
            }
            appendLine("正文摘录:")
            append(strippedBody.take(2600))
        }

        return ScrapedWebRecipePage(
            finalUrl = finalUrl,
            platformLabel = platform,
            title = title,
            coverImageUrl = coverUrl,
            extractedIngredients = ingredients,
            extractedStepTexts = stepTexts,
            plainTextExcerpt = combinedExcerpt,
        )
    }

    fun buildFallbackRecipe(scraped: ScrapedWebRecipePage): Recipe {
        val rawSteps = scraped.extractedStepTexts.ifEmpty {
            scraped.plainTextExcerpt.lines()
                .filter { it.length in 10..120 && !it.startsWith("标题:") }
                .take(6)
        }.ifEmpty {
            listOf(
                "按食谱备齐《${scraped.title}》所需主料与调味料并清洗改刀。",
                "热锅凉油爆香基础香料，下主料翻炒至变色断生。",
                "加入调味汁翻匀，按需焖煮入味后大火收浓汤汁出锅。",
            )
        }

        val steps = rawSteps.take(8).mapIndexed { idx, txt ->
            val tag = RecipeJsonCodec.inferActionVisualTag(txt)
            val isPassive = txt.contains("蒸") || txt.contains("焖") || txt.contains("炖") || txt.contains("腌")
            CookingStep(
                index = idx,
                title = txt.take(16).trimEnd('，', '。', ',', '.'),
                instruction = txt,
                durationSeconds = if (isPassive) 360 else 120,
                heatLevel = if (isPassive) "中小火" else "中大火",
                activityType = if (isPassive) StepActivityType.PASSIVE else StepActivityType.ACTIVE,
                safetyTip = "注意灶台火候与热油蒸汽防护。",
                actionVisualTag = tag,
            )
        }

        return Recipe(
            id = "web_${System.currentTimeMillis()}",
            title = scraped.title,
            summary = "已从${scraped.platformLabel}解析提取的结构化步骤菜谱。",
            servings = 2,
            difficulty = "图文精选",
            sourceType = RecipeSourceType.WEB_LINK,
            sourceUrl = scraped.finalUrl,
            coverUrlOrPath = scraped.coverImageUrl,
            totalDurationSeconds = steps.sumOf { it.durationSeconds },
            ingredients = scraped.extractedIngredients.ifEmpty {
                listOf(
                    IngredientItem("${scraped.title}主料", "1份", "主料"),
                    IngredientItem("常用调味料", "适量", "调料"),
                )
            },
            steps = steps,
        )
    }

    private fun cleanHtmlEntities(raw: String): String =
        raw.replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
}
