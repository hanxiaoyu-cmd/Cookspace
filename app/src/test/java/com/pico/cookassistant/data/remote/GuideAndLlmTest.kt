package com.pico.cookassistant.data.remote

import com.pico.cookassistant.domain.model.RecipeSourceType
import com.pico.cookassistant.domain.model.StepActivityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideAndLlmTest {

    @Test
    fun parseDescriptionTimestamps_extractsOrderedVideoChapters() {
        val desc = """
            家常糖醋排骨保姆级教程：
            00:12 排骨冷水焯水去腥
            01:35 小火炒冰糖琥珀糖色
            03:10 加开水盖盖焖煮入味
            04:50 大火收浓糖醋汁装盘
        """.trimIndent()

        val steps = BilibiliGuideClient.parseDescriptionTimestamps(desc, totalDurationSeconds = 350)
        assertEquals(4, steps.size)
        assertEquals(12, steps[0].videoTimestampSeconds)
        assertEquals(95, steps[1].videoTimestampSeconds)
        assertEquals(StepActivityType.PASSIVE, steps[2].activityType)
        assertEquals(350, steps[3].videoEndTimestampSeconds)
    }

    @Test
    fun buildProportionalFallbackSteps_generatesFiveMonotonicStages() {
        val steps = BilibiliGuideClient.buildProportionalFallbackSteps("葱油拌面", totalDurationSeconds = 300)
        assertEquals(5, steps.size)
        for (i in 0 until steps.lastIndex) {
            assertTrue(steps[i].videoTimestampSeconds!! < steps[i + 1].videoTimestampSeconds!!)
        }
    }

    @Test
    fun parseRecipeJson_stripsMarkdownCodeFenceAndNormalizesTimestamps() {
        val fencedJson = """
            下面是为您生成的结构化JSON菜谱：
            ```json
            {
              "title": "宫保鸡丁",
              "summary": "糊辣荔枝口川味经典",
              "servings": 2,
              "difficulty": "家常",
              "ingredients": [
                {"name": "鸡腿肉", "amount": "280g", "category": "主料"},
                {"name": "油炸花生米", "amount": "50g", "category": "配料"}
              ],
              "steps": [
                {
                  "index": 0,
                  "title": "鸡丁切配浆制",
                  "instruction": "鸡腿肉切1.5cm方丁抓匀上浆静置",
                  "videoTimestampSeconds": 10,
                  "durationSeconds": 180,
                  "heatLevel": "无火备菜",
                  "activityType": "PASSIVE",
                  "safetyTip": "刀口朝外平稳改刀",
                  "actionVisualTag": "PREP"
                },
                {
                  "index": 1,
                  "title": "猛火滑炒烹入碗汁",
                  "instruction": "大火下干辣椒花椒爆香，下鸡丁滑散烹入宫保碗汁",
                  "videoTimestampSeconds": 5,
                  "durationSeconds": 90,
                  "heatLevel": "大火",
                  "activityType": "ACTIVE",
                  "safetyTip": "烹醋汁时注意热蒸汽防呛鼻",
                  "actionVisualTag": "FRY"
                }
              ]
            }
            ```
        """.trimIndent()

        val recipe = LlmRecipeClient.parseRecipeJson(
            rawResponse = fencedJson,
            recipeId = "test_kungpao",
            sourceType = RecipeSourceType.AI_GENERATED,
        )
        assertEquals("宫保鸡丁", recipe.title)
        assertEquals(2, recipe.ingredients.size)
        assertEquals(2, recipe.steps.size)
        // Non-monotonic timestamp 5 after 10 must be auto-normalized to > 10
        assertTrue(recipe.steps[1].videoTimestampSeconds!! > recipe.steps[0].videoTimestampSeconds!!)
    }

    @Test
    fun webRecipeParser_extractsJsonLdXiachufangPageCleanly() {
        val sampleHtml = """
            <html>
            <head>
              <meta property="og:title" content="红烧牛肉_下厨房" />
              <script type="application/ld+json">
              {
                "@context": "https://schema.org",
                "@type": "Recipe",
                "name": "秘制红烧牛腩",
                "image": "https://img.example.com/beef.jpg",
                "recipeIngredient": ["牛腩 500g", "冰糖 15g"],
                "recipeInstructions": [
                  {"@type": "HowToStep", "text": "牛腩切块冷水下锅焯透捞出"},
                  {"@type": "HowToStep", "text": "砂锅加开水盖盖小火慢炖45分钟"}
                ]
              }
              </script>
            </head>
            <body>秘制红烧牛腩正文</body>
            </html>
        """.trimIndent()

        val scraped = WebRecipeParser.parseHtmlToScrapedPage("https://www.xiachufang.com/recipe/10001/", sampleHtml)
        assertEquals("下厨房图文食谱", scraped.platformLabel)
        assertEquals("秘制红烧牛腩", scraped.title)
        assertEquals(2, scraped.extractedIngredients.size)
        assertEquals(2, scraped.extractedStepTexts.size)
    }
}
