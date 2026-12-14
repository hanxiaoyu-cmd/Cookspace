package com.pico.cookassistant.data.remote

import com.pico.cookassistant.data.local.RecipeJsonCodec
import com.pico.cookassistant.domain.model.ActionVisualTag
import com.pico.cookassistant.domain.model.BilibiliCandidate
import com.pico.cookassistant.domain.model.BilibiliStreamInfo
import com.pico.cookassistant.domain.model.CookingStep
import com.pico.cookassistant.domain.model.IngredientItem
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.domain.model.RecipeSourceType
import com.pico.cookassistant.domain.model.StepActivityType
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

data class BilibiliVideoContext(
    val bvid: String,
    val cid: Long,
    val title: String,
    val author: String,
    val description: String,
    val durationSeconds: Int,
    val coverUrl: String,
    val chapters: List<Pair<Int, String>>,
    val sampledSubtitles: List<Pair<Int, String>>,
)

object BilibiliGuideClient {
    private const val BILIBILI_REFERER = "https://www.bilibili.com/"
    private const val BILIBILI_ORIGIN = "https://www.bilibili.com"
    private const val FOOD_COOKING_TID = 76 // B站美食制作分区

    private val NON_TUTORIAL_BLACKLIST = listOf(
        "探店", "吃播", "试吃", "开箱", "测评", "全200集", "全100集", "合集",
        "vlog", "大胃王", "自助餐", "挑战", "街头", "夜市", "纪录片", "反应",
    )

    private val TUTORIAL_POSITIVE_KEYWORDS = listOf(
        "教程", "家常", "做法", "秘诀", "详细", "步骤", "手把手", "保姆级", "零失败", "菜谱", "食谱", "大厨",
    )

    private val BVID_REGEX = Regex("(BV[0-9A-Za-z]{10})")
    private val SHORT_LINK_REGEX = Regex("(https?://b23\\.tv/[0-9A-Za-z_-]+)")
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val TIMESTAMP_LINE_REGEX =
        Regex("(?:^|\\s)(\\d{1,2}):(\\d{2})(?::(\\d{2}))?\\s*[-—:：·]?\\s*([^\\n\\r]{2,42})")

    @Volatile
    private var cachedBuvidCookie: String? = null

    fun mediaHeaders(): Map<String, String> = buildMap {
        put("Referer", BILIBILI_REFERER)
        put("Origin", BILIBILI_ORIGIN)
        put("User-Agent", HttpJsonHelper.DEFAULT_DESKTOP_UA)
        cachedBuvidCookie?.let { put("Cookie", it) }
    }

    private fun ensureBuvidCookie(): String {
        cachedBuvidCookie?.let { return it }
        val fetched = runCatching {
            val raw = HttpJsonHelper.getText(
                url = "https://api.bilibili.com/x/frontend/finger/spi",
                headers = mapOf("Referer" to BILIBILI_REFERER),
            )
            val data = JSONObject(raw).optJSONObject("data")
            val b3 = data?.optString("b_3").orEmpty()
            val b4 = data?.optString("b_4").orEmpty()
            if (b3.isNotBlank()) {
                if (b4.isNotBlank()) "buvid3=$b3; buvid4=$b4" else "buvid3=$b3"
            } else {
                "buvid3=COOK_PICO_${System.currentTimeMillis()}infoc"
            }
        }.getOrDefault("buvid3=COOK_PICO_${System.currentTimeMillis()}infoc")
        cachedBuvidCookie = fetched
        return fetched
    }

    fun extractDirectBvidOrNull(input: String): String? {
        val trimmed = input.trim()
        BVID_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        val shortUrl = SHORT_LINK_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
        if (shortUrl != null) {
            val resolved = runCatching { HttpJsonHelper.resolveFinalUrl(shortUrl) }.getOrNull()
            if (resolved != null) {
                BVID_REGEX.find(resolved)?.groupValues?.getOrNull(1)?.let { return it }
            }
        }
        return null
    }

    fun isLikelyCookingTutorial(title: String, durationSeconds: Int): Boolean {
        if (durationSeconds < 60 || durationSeconds > 1200) return false
        val lower = title.lowercase()
        return NON_TUTORIAL_BLACKLIST.none { lower.contains(it.lowercase()) }
    }

    fun scoreCookingTutorial(title: String, description: String, durationSeconds: Int, playCount: Long): Int {
        var score = 20
        val combined = "${title.lowercase()} ${description.lowercase()}"
        TUTORIAL_POSITIVE_KEYWORDS.forEach { kw ->
            if (combined.contains(kw)) score += 14
        }
        if (durationSeconds in 120..600) score += 18
        if (playCount >= 50_000L) score += 10
        if (playCount >= 300_000L) score += 8
        return score
    }

    fun searchCookingCandidates(keyword: String, maxResults: Int = 8): List<BilibiliCandidate> {
        val cookie = ensureBuvidCookie()
        val cleanKeyword = keyword.trim().ifBlank { "番茄炒蛋" }
        val queryWithHint = if (cleanKeyword.contains("做法") || cleanKeyword.contains("教程")) {
            cleanKeyword
        } else {
            "$cleanKeyword 家常做法教程"
        }
        val encoded = URLEncoder.encode(queryWithHint, "UTF-8")
        val endpoints = listOf(
            "https://api.bilibili.com/x/web-interface/search/type?search_type=video&tids=$FOOD_COOKING_TID&keyword=$encoded&page=1&page_size=24",
            "https://api.bilibili.com/x/web-interface/wbi/search/type?search_type=video&tids=$FOOD_COOKING_TID&keyword=$encoded&page=1&page_size=24",
            "https://api.bilibili.com/x/web-interface/search/type?search_type=video&keyword=$encoded&page=1&page_size=24",
        )

        var resultArray: JSONArray? = null
        var lastError: Throwable? = null
        for (url in endpoints) {
            try {
                val raw = HttpJsonHelper.getText(
                    url = url,
                    headers = mapOf(
                        "Referer" to "https://search.bilibili.com/",
                        "Cookie" to cookie,
                    ),
                )
                val root = JSONObject(raw)
                if (root.optInt("code", -1) == 0) {
                    val arr = root.optJSONObject("data")?.optJSONArray("result")
                    if (arr != null && arr.length() > 0) {
                        resultArray = arr
                        break
                    }
                }
            } catch (e: Throwable) {
                lastError = e
            }
        }

        if (resultArray == null) {
            throw IllegalStateException("B站美食教程检索受限或无结果: ${lastError?.message ?: "请检查网络"}")
        }

        val candidates = mutableListOf<BilibiliCandidate>()
        for (i in 0 until resultArray.length()) {
            val item = resultArray.optJSONObject(i) ?: continue
            val bvid = item.optString("bvid").trim()
            if (bvid.isEmpty()) continue
            val rawTitle = stripHtml(item.optString("title"))
            val durationSec = parseDurationTextToSeconds(item.optString("duration", "3:00"))
            if (!isLikelyCookingTutorial(rawTitle, durationSec)) continue
            val desc = stripHtml(item.optString("description"))
            val playCount = item.optLong("play", 0L)
            val pic = normalizeCoverUrl(item.optString("pic"))
            val author = item.optString("author", "B站美食UP主")
            val score = scoreCookingTutorial(rawTitle, desc, durationSec, playCount)
            candidates.add(
                BilibiliCandidate(
                    bvid = bvid,
                    title = rawTitle,
                    author = author,
                    durationSeconds = durationSec,
                    playCount = playCount,
                    coverUrl = pic,
                    description = desc,
                    tutorialScore = score,
                ),
            )
        }

        return candidates
            .distinctBy { it.bvid }
            .sortedByDescending { it.tutorialScore }
            .take(maxResults)
    }

    fun fetchVideoContext(bvid: String): BilibiliVideoContext {
        val cookie = ensureBuvidCookie()
        val headers = mapOf("Referer" to BILIBILI_REFERER, "Cookie" to cookie)

        var cid = 0L
        var title = ""
        var author = "B站美食UP主"
        var description = ""
        var durationSeconds = 300
        var coverUrl = ""

        // Primary: /x/web-interface/view
        runCatching {
            val viewRaw = HttpJsonHelper.getText(
                url = "https://api.bilibili.com/x/web-interface/view?bvid=$bvid",
                headers = headers,
            )
            val root = JSONObject(viewRaw)
            if (root.optInt("code", -1) == 0) {
                val data = root.getJSONObject("data")
                cid = data.optLong("cid", 0L)
                if (cid == 0L) {
                    cid = data.optJSONArray("pages")?.optJSONObject(0)?.optLong("cid", 0L) ?: 0L
                }
                title = stripHtml(data.optString("title"))
                description = data.optString("desc")
                durationSeconds = data.optInt("duration", 300).coerceAtLeast(60)
                coverUrl = normalizeCoverUrl(data.optString("pic"))
                author = data.optJSONObject("owner")?.optString("name").orEmpty().ifBlank { author }
            }
        }

        // Fallback when /x/web-interface/view hits HTTP 412 or -403: pagelist + search by bvid
        if (cid == 0L) {
            val pageRaw = HttpJsonHelper.getText(
                url = "https://api.bilibili.com/x/player/pagelist?bvid=$bvid",
                headers = headers,
            )
            val pageRoot = JSONObject(pageRaw)
            val firstPage = pageRoot.optJSONArray("data")?.optJSONObject(0)
                ?: throw IllegalStateException("无法获取视频分P信息 ($bvid)")
            cid = firstPage.optLong("cid", 0L)
            durationSeconds = firstPage.optInt("duration", 300).coerceAtLeast(60)
            title = firstPage.optString("part").ifBlank { "B站美食教程 $bvid" }

            runCatching {
                val searchMatch = searchCookingCandidates(bvid, maxResults = 3).firstOrNull { it.bvid == bvid }
                if (searchMatch != null) {
                    title = searchMatch.title.ifBlank { title }
                    description = searchMatch.description
                    coverUrl = searchMatch.coverUrl
                    author = searchMatch.author
                }
            }
        }

        // Extract chapters (view_points) and CC/AI subtitles from /x/player/v2
        val chapters = mutableListOf<Pair<Int, String>>()
        val subtitles = mutableListOf<Pair<Int, String>>()
        runCatching {
            val playerRaw = HttpJsonHelper.getText(
                url = "https://api.bilibili.com/x/player/v2?bvid=$bvid&cid=$cid",
                headers = headers,
            )
            val data = JSONObject(playerRaw).optJSONObject("data")
            val vpArr = data?.optJSONArray("view_points")
            if (vpArr != null) {
                for (i in 0 until vpArr.length()) {
                    val vp = vpArr.optJSONObject(i) ?: continue
                    val fromSec = vp.optInt("from", 0).coerceAtLeast(0)
                    val content = vp.optString("content").trim()
                    if (content.isNotEmpty()) {
                        chapters.add(fromSec to content)
                    }
                }
            }
            val subArr = data?.optJSONObject("subtitle")?.optJSONArray("subtitles")
            val firstSubUrl = subArr?.optJSONObject(0)?.optString("subtitle_url").orEmpty()
            if (firstSubUrl.isNotBlank()) {
                val fullSubUrl = normalizeCoverUrl(firstSubUrl)
                val subRaw = HttpJsonHelper.getText(fullSubUrl, headers = headers)
                val bodyArr = JSONObject(subRaw).optJSONArray("body")
                if (bodyArr != null && bodyArr.length() > 0) {
                    val total = bodyArr.length()
                    val step = (total / 80).coerceAtLeast(1)
                    var idx = 0
                    while (idx < total && subtitles.size < 80) {
                        val lineObj = bodyArr.optJSONObject(idx)
                        if (lineObj != null) {
                            val sec = lineObj.optDouble("from", 0.0).toInt().coerceAtLeast(0)
                            val txt = lineObj.optString("content").trim()
                            if (txt.isNotEmpty()) {
                                subtitles.add(sec to txt)
                            }
                        }
                        idx += step
                    }
                }
            }
        }

        return BilibiliVideoContext(
            bvid = bvid,
            cid = cid,
            title = title.ifBlank { "B站美食视频 $bvid" },
            author = author,
            description = description,
            durationSeconds = durationSeconds,
            coverUrl = coverUrl,
            chapters = chapters.sortedBy { it.first },
            sampledSubtitles = subtitles.sortedBy { it.first },
        )
    }

    /**
     * Resolves progressive MP4 direct stream (`fnval=1`, preferring 720P `64`, then `32`, `16`)
     * for stable TextureView + MediaPlayer rendering inside PICO Spatial containers.
     */
    fun resolveMp4Stream(bvid: String, cid: Long): BilibiliStreamInfo {
        val cookie = ensureBuvidCookie()
        val headers = mapOf("Referer" to BILIBILI_REFERER, "Cookie" to cookie)
        val qualities = listOf(64, 32, 16)
        var lastErr: Throwable? = null
        for (qn in qualities) {
            try {
                val url =
                    "https://api.bilibili.com/x/player/playurl?bvid=$bvid&cid=$cid&qn=$qn&fnval=1&platform=html5&high_quality=1"
                val raw = HttpJsonHelper.getText(url, headers = headers)
                val root = JSONObject(raw)
                if (root.optInt("code", -1) != 0) continue
                val data = root.optJSONObject("data") ?: continue
                val durl = data.optJSONArray("durl")?.optJSONObject(0) ?: continue
                val mp4Url = durl.optString("url").trim()
                if (mp4Url.startsWith("http")) {
                    return BilibiliStreamInfo(
                        mp4Url = mp4Url,
                        headers = mediaHeaders(),
                        qualityCode = data.optInt("quality", qn),
                        cid = cid,
                    )
                }
            } catch (e: Throwable) {
                lastErr = e
            }
        }
        throw IllegalStateException("解析 B 站 MP4 视频流失败: ${lastErr?.message ?: "无可用直链"}")
    }

    /**
     * Fallback 1: Parses explicit timestamps (e.g. `00:15 准备食材`, `01:40 下锅翻炒`) from description/chapters.
     */
    fun parseDescriptionTimestamps(
        description: String,
        totalDurationSeconds: Int,
    ): List<CookingStep> {
        val matches = TIMESTAMP_LINE_REGEX.findAll(description).toList()
        if (matches.size < 2) return emptyList()

        val rawPoints = matches.mapNotNull { m ->
            val g1 = m.groupValues[1].toIntOrNull() ?: return@mapNotNull null
            val g2 = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
            val g3 = m.groupValues.getOrNull(3)?.takeIf { it.isNotBlank() }?.toIntOrNull()
            val sec = if (g3 != null) g1 * 3600 + g2 * 60 + g3 else g1 * 60 + g2
            val label = m.groupValues[4].trim()
            if (sec >= totalDurationSeconds || label.isBlank()) null else sec to label
        }.distinctBy { it.first }.sortedBy { it.first }

        if (rawPoints.size < 2) return emptyList()

        return rawPoints.mapIndexed { idx, (startSec, label) ->
            val endSec = rawPoints.getOrNull(idx + 1)?.first ?: totalDurationSeconds
            val span = (endSec - startSec).coerceIn(30, 900)
            val tag = RecipeJsonCodec.inferActionVisualTag(label)
            val isPassive = label.contains("蒸") || label.contains("焖") || label.contains("炖") || label.contains("腌")
            CookingStep(
                index = idx,
                title = label.take(22),
                instruction = "对照视频 ${formatMmSs(startSec)} - ${formatMmSs(endSec)} 演示完成：$label。",
                durationSeconds = span,
                heatLevel = inferHeatLevel(label),
                activityType = if (isPassive) StepActivityType.PASSIVE else StepActivityType.ACTIVE,
                safetyTip = inferSafetyTip(tag),
                videoTimestampSeconds = startSec,
                videoEndTimestampSeconds = endSec,
                actionVisualTag = tag,
            )
        }
    }

    /**
     * Fallback 2: 5-phase proportional cooking split when neither LLM nor timestamps are available.
     */
    fun buildProportionalFallbackSteps(
        dishTitle: String,
        totalDurationSeconds: Int,
    ): List<CookingStep> {
        val safeTotal = totalDurationSeconds.coerceAtLeast(150)
        val ratios = listOf(0.0f, 0.18f, 0.38f, 0.65f, 0.85f, 1.0f)
        val phaseMeta = listOf(
            Triple("食材改刀与调味准备", ActionVisualTag.PREP, "无火备菜"),
            Triple("起锅预热与底料爆香", ActionVisualTag.FRY, "中大火"),
            Triple("主料下锅核心烹制", ActionVisualTag.FRY, "大火"),
            Triple("调味融合与火候焖烧", ActionVisualTag.SIMMER, "中小火"),
            Triple("大火收汁与装盘点缀", ActionVisualTag.PLATE, "大火"),
        )
        return phaseMeta.mapIndexed { idx, (phaseTitle, tag, heat) ->
            val startSec = (safeTotal * ratios[idx]).toInt()
            val endSec = (safeTotal * ratios[idx + 1]).toInt().coerceAtLeast(startSec + 20)
            val realCookSec = (endSec - startSec).coerceIn(45, 600)
            CookingStep(
                index = idx,
                title = phaseTitle,
                instruction = "观看《$dishTitle》视频 ${formatMmSs(startSec)} 至 ${formatMmSs(endSec)} 片段，跟随完成$phaseTitle。",
                durationSeconds = realCookSec,
                heatLevel = heat,
                activityType = if (tag == ActionVisualTag.SIMMER) StepActivityType.PASSIVE else StepActivityType.ACTIVE,
                safetyTip = inferSafetyTip(tag),
                videoTimestampSeconds = startSec,
                videoEndTimestampSeconds = endSec,
                actionVisualTag = tag,
            )
        }
    }

    fun buildFallbackRecipeFromContext(ctx: BilibiliVideoContext): Recipe {
        val chapterText = ctx.chapters.joinToString("\n") { (sec, txt) -> "${formatMmSs(sec)} $txt" }
        val steps = parseDescriptionTimestamps(
            description = if (chapterText.isNotBlank()) chapterText else ctx.description,
            totalDurationSeconds = ctx.durationSeconds,
        ).ifEmpty {
            buildProportionalFallbackSteps(ctx.title, ctx.durationSeconds)
        }
        return Recipe(
            id = "bili_${ctx.bvid}",
            title = cleanDishTitle(ctx.title),
            summary = "来自 B 站 UP 主「${ctx.author}」的实操视频教程（支持步骤时间戳跳转与单步 A-B 循环跟练）。",
            servings = 2,
            difficulty = "视频跟练",
            sourceType = RecipeSourceType.BILIBILI,
            sourceUrl = "https://www.bilibili.com/video/${ctx.bvid}",
            bvid = ctx.bvid,
            cid = ctx.cid,
            coverUrlOrPath = ctx.coverUrl,
            totalDurationSeconds = steps.sumOf { it.durationSeconds },
            ingredients = listOf(
                IngredientItem("${cleanDishTitle(ctx.title)}核心主料", "按视频片头备齐", "主料"),
                IngredientItem("葱姜蒜基础香料", "适量", "配料"),
                IngredientItem("盐 / 生抽 / 料酒 / 食用油", "按口味调整", "调料"),
            ),
            steps = steps,
        )
    }

    private fun cleanDishTitle(raw: String): String =
        raw.replace(Regex("【[^】]*】|\\[[^]]*]"), "").trim().take(24).ifBlank { raw.take(24) }

    private fun parseDurationTextToSeconds(raw: String): Int {
        val parts = raw.trim().split(":").mapNotNull { it.trim().toIntOrNull() }
        return when (parts.size) {
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            2 -> parts[0] * 60 + parts[1]
            1 -> parts[0]
            else -> 240
        }
    }

    private fun stripHtml(raw: String): String =
        HTML_TAG_REGEX.replace(raw, "")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .trim()

    private fun normalizeCoverUrl(raw: String): String = when {
        raw.startsWith("//") -> "https:$raw"
        raw.startsWith("http://") -> "https://" + raw.removePrefix("http://")
        else -> raw
    }

    private fun formatMmSs(sec: Int): String = "%02d:%02d".format(sec / 60, sec % 60)

    private fun inferHeatLevel(text: String): String = when {
        text.contains("大火") || text.contains("爆") || text.contains("焯") || text.contains("收汁") -> "大火"
        text.contains("小火") || text.contains("焖") || text.contains("炖") -> "中小火"
        text.contains("切") || text.contains("洗") || text.contains("腌") || text.contains("备") -> "无火备菜"
        else -> "中火"
    }

    private fun inferSafetyTip(tag: ActionVisualTag): String = when (tag) {
        ActionVisualTag.PREP -> "用刀时手指内扣护指，生熟砧板分开更卫生。"
        ActionVisualTag.BOIL -> "食材贴近水面滑入沸水锅，小心滚水溅烫。"
        ActionVisualTag.STEAM -> "揭开蒸锅盖时侧身避开正面高温蒸汽，佩戴防烫手套。"
        ActionVisualTag.SIMMER -> "焖煮中途留意锅内水量，防止汤汁烧干糊底。"
        ActionVisualTag.SAUCE -> "大火收汁阶段糖分和淀粉易粘底，请连续翻炒。"
        ActionVisualTag.PLATE -> "关火后再平稳盛盘，泼热油前确认葱丝已沥干水分。"
        ActionVisualTag.FRY -> "食材下油锅前控干表面明水，避免热油剧烈飞溅。"
    }
}
