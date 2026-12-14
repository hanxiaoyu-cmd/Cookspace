package com.pico.cookassistant.ui

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pico.cookassistant.audio.AlertSoundPlayer
import com.pico.cookassistant.data.local.LocalRecipeStore
import com.pico.cookassistant.data.local.SampleRecipes
import com.pico.cookassistant.data.remote.BilibiliGuideClient
import com.pico.cookassistant.data.remote.LlmRecipeClient
import com.pico.cookassistant.data.remote.WebRecipeParser
import com.pico.cookassistant.domain.model.AiSettingsConfig
import com.pico.cookassistant.domain.model.BilibiliCandidate
import com.pico.cookassistant.domain.model.BilibiliStreamInfo
import com.pico.cookassistant.domain.model.CookingHistoryRecord
import com.pico.cookassistant.domain.model.CookingStep
import com.pico.cookassistant.domain.model.CopilotQaTurn
import com.pico.cookassistant.domain.model.KitchenEquipmentProfile
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.domain.model.RecipeSourceType
import com.pico.cookassistant.domain.scheduler.CookingScheduler
import com.pico.cookassistant.domain.scheduler.ParallelSchedulePlan
import com.pico.cookassistant.domain.timer.KitchenTimerItem
import com.pico.cookassistant.domain.timer.MultiTimerEngine
import com.pico.cookassistant.domain.timer.TimerAlertEvent
import com.pico.spatial.core.ecs.Entity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainNavTab(val title: String) {
    RECIPES("菜谱"),
    PREP("备料"),
    GUIDE("跟做"),
    TIMELINE("排程"),
    SETTINGS("设置"),
}

enum class SideWingMode {
    MENU,
    TIMER,
}

data class SavedMrPose(
    val x: Float,
    val y: Float,
    val z: Float,
    val yawDegrees: Float,
    val scale: Float = 1.0f,
    val dockedToSurface: Boolean = false,
)

class CookingStateHolder(context: Context) {
    private val appContext = context.applicationContext
    val store = LocalRecipeStore(appContext)
    val soundPlayer = AlertSoundPlayer(appContext)
    val timerEngine = MultiTimerEngine { SystemClock.elapsedRealtime() }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var toastDismissJob: Job? = null

    // Navigation & container state
    var selectedTabIndex by mutableIntStateOf(0)
    var isSideWingExpanded by mutableStateOf(true)
    var sideWingMode by mutableStateOf(SideWingMode.MENU)
    var isInMrStage by mutableStateOf(false)

    // Recipes & strict user-chosen multi-dish menu
    val allRecipes = mutableStateListOf<Recipe>()
    val selectedRecipeIds = mutableStateListOf<String>()
    var activeGuideRecipeId by mutableStateOf("")
    val stepIndexByRecipe = mutableStateMapOf<String, Int>()

    // Prep checklist persistence
    val checkedPrepKeys = mutableStateListOf<String>()

    // Dynamic search / import / AI state
    var isBusyLoading by mutableStateOf(false)
    var isRecalibratingTiming by mutableStateOf(false)
    var loadingMessage by mutableStateOf("")
    var statusBannerMessage by mutableStateOf("")
    private data class CachedStreamEntry(
        val info: BilibiliStreamInfo,
        val fetchedAtMs: Long,
    )

    companion object {
        private const val STREAM_CACHE_TTL_MS = 45L * 60L * 1000L
    }

    val bilibiliCandidates = mutableStateListOf<BilibiliCandidate>()
    private val streamCache = mutableStateMapOf<String, CachedStreamEntry>()

    // Video playback sync, seamless Main <-> MR continuation, playback speed & Step A-B loop
    var videoSeekRequestToken by mutableIntStateOf(0)
    var videoTargetSeekSeconds by mutableIntStateOf(0)
    var isVideoPausedRequested by mutableStateOf(false)
    var isStepAbLoopEnabled by mutableStateOf(false)
    var isMrFloatingVideoVisible by mutableStateOf(true)
    var videoPlaybackSpeed by mutableFloatStateOf(1.0f)
    var videoTogglePlayPauseToken by mutableIntStateOf(0)
    var isVideoCurrentlyPlaying by mutableStateOf(false)
    private val videoPositionByRecipe = LinkedHashMap<String, Int>()

    // Timers & ringing dialog state
    val activeTimers = mutableStateListOf<KitchenTimerItem>()
    var activeAlertDialogEvent by mutableStateOf<TimerAlertEvent?>(null)
    var isSoundAlertEnabled by mutableStateOf(true)
    var customTimerDraftSeconds by mutableIntStateOf(180)

    // MR spatial workspace state & pose persistence across MR re-entries
    var isPlaneSenseEnabled by mutableStateOf(true)
    var isMrLayoutLocked by mutableStateOf(false)
    var isMrHandGestureEnabled by mutableStateOf(true)
    var isMrHandPermissionGranted by mutableStateOf(false)
    var isMrIngredientBowlVisible by mutableStateOf(true)
    var isMrIngredientCardExpanded by mutableStateOf(false)
    val mrExpandedClockSlots = mutableStateListOf<Int>()
    var mrVideoScale by mutableFloatStateOf(1.10f)
    var mrStepScale by mutableFloatStateOf(1.00f)
    var mrDetectedPlaneCount by mutableIntStateOf(0)
    var mrStepWallDocked by mutableStateOf(false)
    var mrVideoWallDocked by mutableStateOf(false)
    val mrSavedPoses = LinkedHashMap<String, SavedMrPose>()
    var mrSurfaceSnapFeedback by mutableStateOf("已就绪")
    var mrResetLayoutToken by mutableIntStateOf(0)

    fun toggleMrClockExpanded(slot: Int) {
        if (slot in mrExpandedClockSlots) {
            mrExpandedClockSlots.remove(slot)
        } else {
            mrExpandedClockSlots.add(slot)
        }
    }

    fun ensureActiveRecipeForMr(): Recipe? {
        activeGuideRecipe?.let { return it }
        val first = allRecipes.firstOrNull() ?: return null
        if (first.id !in selectedRecipeIds) {
            selectedRecipeIds.add(first.id)
            store.saveSelectedRecipeIds(selectedRecipeIds.toList())
        }
        activeGuideRecipeId = first.id
        showToast("已为你载入热门教程《${first.title}》")
        return first
    }

    fun recordVideoPlaybackPosition(recipeId: String, seconds: Int) {
        if (recipeId.isNotBlank() && seconds >= 0) {
            videoPositionByRecipe[recipeId] = seconds
        }
    }

    fun savedVideoPlaybackPosition(recipeId: String): Int =
        videoPositionByRecipe[recipeId] ?: 0

    fun cycleVideoPlaybackSpeed() {
        val next = when {
            videoPlaybackSpeed < 0.90f -> 1.0f
            videoPlaybackSpeed < 1.15f -> 1.25f
            videoPlaybackSpeed < 1.40f -> 1.5f
            else -> 0.75f
        }
        videoPlaybackSpeed = next
        val label = if (next < 1.0f) "0.75× 慢放看动作" else "${next}× 播放"
        showToast("已切换教程视频为 $label")
    }

    // On-demand In-Step AI Chef Q&A
    var isCopilotBusy by mutableStateOf(false)
    var copilotStreamingDraft by mutableStateOf("")
    val copilotHistory = mutableStateListOf<CopilotQaTurn>()

    // Kitchen equipment profile, check-in history & AI config
    val cookingHistory = mutableStateListOf<CookingHistoryRecord>()
    var aiSettings by mutableStateOf(AiSettingsConfig())
    var equipmentProfile by mutableStateOf(KitchenEquipmentProfile())

    init {
        val builtins = SampleRecipes.all
        val customs = store.loadCustomRecipes().filter { it.id !in SampleRecipes.builtinIds }
        allRecipes.addAll(builtins)
        allRecipes.addAll(customs)
        allRecipes.forEach { stepIndexByRecipe[it.id] = 0 }

        val validIds = allRecipes.map { it.id }.toSet()
        val persistedSelected = store.loadSelectedRecipeIds().filter { it in validIds }
        selectedRecipeIds.addAll(persistedSelected)
        activeGuideRecipeId = persistedSelected.firstOrNull().orEmpty()

        checkedPrepKeys.addAll(store.loadCheckedPrepItems())
        aiSettings = store.loadAiSettings()
        equipmentProfile = store.loadEquipmentProfile()
        isSoundAlertEnabled = store.loadSoundEnabled()
        cookingHistory.addAll(store.loadCookingHistory())

        startMonotonicTimerTicker()
        backfillMissingRecipeCoversInBackground()
    }

    private fun backfillMissingRecipeCoversInBackground() {
        val targets = allRecipes.filter { recipe ->
            val isAi = recipe.sourceType == RecipeSourceType.AI_GENERATED
            val hasOldScrapedThumb = isAi && (
                recipe.coverUrlOrPath.contains("hdslb.com") ||
                    recipe.coverUrlOrPath.contains("bilibili.com")
                )
            (recipe.sourceType != RecipeSourceType.BUILTIN && recipe.coverUrlOrPath.isBlank()) || hasOldScrapedThumb
        }
        if (targets.isEmpty()) return
        scope.launch {
            var changed = false
            for (recipe in targets) {
                val aiCover = withContext(Dispatchers.IO) {
                    LlmRecipeClient.generateOrFallbackAiDishCover(
                        dishTitle = recipe.title,
                        recipeId = recipe.id,
                        imageCacheDir = store.imageCacheDir,
                    )
                }
                if (aiCover.isNotBlank()) {
                    val idx = allRecipes.indexOfFirst { it.id == recipe.id }
                    if (idx >= 0) {
                        val current = allRecipes[idx]
                        val cleanedSteps = if (current.sourceType == RecipeSourceType.AI_GENERATED) {
                            current.steps.map { s ->
                                val oldImg = s.imageUrlOrPath.orEmpty()
                                if (oldImg.isBlank() || oldImg.contains("hdslb.com") || oldImg.contains("bilibili.com")) {
                                    s.copy(imageUrlOrPath = aiCover)
                                } else {
                                    s
                                }
                            }
                        } else {
                            current.steps
                        }
                        allRecipes[idx] = current.copy(
                            coverUrlOrPath = aiCover,
                            steps = cleanedSteps,
                        )
                        changed = true
                    }
                }
            }
            if (changed) {
                store.saveCustomRecipes(allRecipes)
            }
        }
    }

    fun showToast(message: String, durationMs: Long = 3500L) {
        statusBannerMessage = message
        toastDismissJob?.cancel()
        if (message.isNotBlank()) {
            toastDismissJob = scope.launch {
                delay(durationMs)
                if (statusBannerMessage == message) {
                    statusBannerMessage = ""
                }
            }
        }
    }

    fun dismissToast() {
        toastDismissJob?.cancel()
        statusBannerMessage = ""
    }

    val selectedRecipes: List<Recipe>
        get() = allRecipes.filter { it.id in selectedRecipeIds }

    val activeGuideRecipe: Recipe?
        get() = allRecipes.firstOrNull { it.id == activeGuideRecipeId }
            ?: selectedRecipes.firstOrNull()

    val activeGuideStepIndex: Int
        get() {
            val recipe = activeGuideRecipe ?: return 0
            val raw = stepIndexByRecipe[recipe.id] ?: 0
            return raw.coerceIn(0, (recipe.steps.size - 1).coerceAtLeast(0))
        }

    val activeGuideStep: CookingStep?
        get() = activeGuideRecipe?.steps?.getOrNull(activeGuideStepIndex)

    val currentSchedulePlan: ParallelSchedulePlan
        get() = CookingScheduler.buildSchedule(selectedRecipes)

    val activeTimerCountBadge: Int
        get() = activeTimers.count {
            it.status != com.pico.cookassistant.domain.timer.TimerRiskStatus.COMPLETED || !it.acknowledged
        }

    fun toggleSelectRecipe(recipeId: String) {
        if (recipeId in selectedRecipeIds) {
            selectedRecipeIds.remove(recipeId)
            if (activeGuideRecipeId == recipeId) {
                activeGuideRecipeId = selectedRecipeIds.firstOrNull().orEmpty()
            }
        } else {
            selectedRecipeIds.add(recipeId)
            activeGuideRecipeId = recipeId
            if (!isInMrStage) {
                sideWingMode = SideWingMode.MENU
                isSideWingExpanded = true
            }
        }
        store.saveSelectedRecipeIds(selectedRecipeIds.toList())
    }

    fun removeRecipeFromMenu(recipeId: String) {
        if (selectedRecipeIds.remove(recipeId)) {
            if (activeGuideRecipeId == recipeId) {
                activeGuideRecipeId = selectedRecipeIds.firstOrNull().orEmpty()
            }
            store.saveSelectedRecipeIds(selectedRecipeIds.toList())
        }
    }

    fun clearSelectedMenu() {
        selectedRecipeIds.clear()
        activeGuideRecipeId = ""
        store.saveSelectedRecipeIds(emptyList())
        showToast("已清空今日菜单清单")
    }

    fun switchActiveGuideRecipe(recipeId: String) {
        if (recipeId !in selectedRecipeIds) {
            selectedRecipeIds.add(recipeId)
            store.saveSelectedRecipeIds(selectedRecipeIds.toList())
        }
        activeGuideRecipeId = recipeId
        val step = activeGuideStep
        if (step?.videoTimestampSeconds != null) {
            seekVideoToSeconds(step.videoTimestampSeconds)
        }
    }

    fun jumpToRecipeStep(recipeId: String, stepIndex: Int, switchToGuideTab: Boolean = false) {
        val recipe = allRecipes.firstOrNull { it.id == recipeId } ?: return
        val clamped = stepIndex.coerceIn(0, (recipe.steps.size - 1).coerceAtLeast(0))
        if (recipeId !in selectedRecipeIds) {
            selectedRecipeIds.add(recipeId)
            store.saveSelectedRecipeIds(selectedRecipeIds.toList())
        }
        activeGuideRecipeId = recipeId
        stepIndexByRecipe[recipeId] = clamped
        recipe.steps.getOrNull(clamped)?.videoTimestampSeconds?.let { ts ->
            seekVideoToSeconds(ts)
        }
        if (switchToGuideTab) {
            selectedTabIndex = MainNavTab.GUIDE.ordinal
        }
    }

    fun moveGuideStep(delta: Int) {
        val recipe = activeGuideRecipe ?: return
        val next = (activeGuideStepIndex + delta).coerceIn(0, (recipe.steps.size - 1).coerceAtLeast(0))
        stepIndexByRecipe[recipe.id] = next
        recipe.steps.getOrNull(next)?.videoTimestampSeconds?.let { ts ->
            seekVideoToSeconds(ts)
        }
    }

    fun seekVideoToSeconds(seconds: Int) {
        isVideoPausedRequested = false
        videoTargetSeekSeconds = seconds.coerceAtLeast(0)
        videoSeekRequestToken++
    }

    fun requestToggleVideoPlayPause() {
        isVideoPausedRequested = false
        videoTogglePlayPauseToken++
    }

    fun togglePrepItem(key: String) {
        if (key in checkedPrepKeys) {
            checkedPrepKeys.remove(key)
        } else {
            checkedPrepKeys.add(key)
        }
        store.saveCheckedPrepItems(checkedPrepKeys.toSet())
    }

    fun resetPrepItemsForSelected() {
        val prefixes = selectedRecipes.map { "${it.id}::" }
        checkedPrepKeys.removeAll { key -> prefixes.any { key.startsWith(it) } }
        store.saveCheckedPrepItems(checkedPrepKeys.toSet())
        showToast("已重置当前菜品的备料勾选")
    }

    fun startCurrentStepTimer(
        durationOverrideSeconds: Int? = null,
        potZoneOverride: String? = null,
    ) {
        val recipe = activeGuideRecipe
        val step = activeGuideStep
        val targetDuration = (durationOverrideSeconds ?: step?.durationSeconds ?: customTimerDraftSeconds)
            .coerceIn(10, 7200)
        val label = if (recipe != null && step != null) {
            "${recipe.title} · ${step.title}"
        } else {
            "灶台自定义计时"
        }
        startNamedTimer(
            label = label,
            durationSeconds = targetDuration,
            recipeId = recipe?.id,
            stepIndex = step?.index,
            potZoneLabel = potZoneOverride,
        )
    }

    fun startNamedTimer(
        label: String,
        durationSeconds: Int,
        recipeId: String? = null,
        stepIndex: Int? = null,
        potZoneLabel: String? = null,
    ): String {
        val safeSeconds = durationSeconds.coerceIn(10, 7200)
        val id = timerEngine.startTimer(
            label = label,
            durationSeconds = safeSeconds,
            recipeId = recipeId,
            stepIndex = stepIndex,
            potZoneLabel = potZoneLabel,
        )
        if (!isInMrStage) {
            sideWingMode = SideWingMode.TIMER
            isSideWingExpanded = true
        }
        refreshTimersNow()
        val mins = safeSeconds / 60
        val secs = safeSeconds % 60
        val durStr = when {
            mins == 0 -> "${secs}秒"
            secs == 0 -> "${mins}分钟"
            else -> "${mins}分${secs}秒"
        }
        showToast("已启动计时 · $label（$durStr）")
        return id
    }

    fun togglePauseTimer(timerId: String) {
        timerEngine.togglePauseResume(timerId)
        refreshTimersNow()
    }

    fun adjustTimerSeconds(timerId: String, deltaSeconds: Int) {
        timerEngine.addSeconds(timerId, deltaSeconds)
        if (deltaSeconds > 0 && activeAlertDialogEvent?.timerId == timerId) {
            activeAlertDialogEvent = null
        }
        refreshTimersNow()
    }

    fun addMinuteToTimer(timerId: String) {
        adjustTimerSeconds(timerId, 60)
    }

    fun acknowledgeTimerAlarm(timerId: String) {
        timerEngine.acknowledgeAlarm(timerId)
        if (activeAlertDialogEvent?.timerId == timerId) {
            activeAlertDialogEvent = null
        }
        refreshTimersNow()
    }

    fun silenceAnyRingingAlarm(preferredTimerId: String? = null): Boolean {
        val target = preferredTimerId?.let { id -> activeTimers.firstOrNull { it.id == id && it.isRinging } }
            ?: activeTimers.firstOrNull { it.isRinging }
            ?: return false
        acknowledgeTimerAlarm(target.id)
        return true
    }

    fun removeTimer(timerId: String) {
        soundPlayer.unbindTimerBeaconEntity(timerId)
        timerEngine.removeTimer(timerId)
        if (activeAlertDialogEvent?.timerId == timerId) {
            activeAlertDialogEvent = null
        }
        refreshTimersNow()
    }

    fun bindBeaconEntityForAudio(timerId: String, entity: Entity) {
        soundPlayer.bindTimerBeaconEntity(timerId, entity)
    }

    fun unbindBeaconEntityForAudio(timerId: String) {
        soundPlayer.unbindTimerBeaconEntity(timerId)
    }

    fun toggleSoundEnabled(enabled: Boolean) {
        isSoundAlertEnabled = enabled
        store.saveSoundEnabled(enabled)
        showToast(if (enabled) "已开启计时提示音" else "已静音计时提示音", 2000L)
    }

    fun updateAiSettingsConfig(newConfig: AiSettingsConfig) {
        val normalized = newConfig.copy(enableStreaming = true, enableVoiceControl = false)
        aiSettings = normalized
        store.saveAiSettings(normalized)
        showToast("已保存设置 · ${normalized.providerPreset.displayName}")
    }

    fun updateEquipmentProfile(newProfile: KitchenEquipmentProfile) {
        equipmentProfile = newProfile
        store.saveEquipmentProfile(newProfile)
        showToast("已切换厨房设备 · ${newProfile.shortSummary}")
    }

    fun recalibrateActiveRecipeForEquipment() {
        val target = activeGuideRecipe ?: return
        if (isRecalibratingTiming) return
        if (!aiSettings.isChatConfigured) {
            showToast("请先在「设置」中配置大模型 API Key")
            return
        }
        scope.launch {
            isRecalibratingTiming = true
            try {
                val updated = withContext(Dispatchers.IO) {
                    LlmRecipeClient.recalibrateStepDurationsForEquipment(
                        recipe = target,
                        equipment = equipmentProfile,
                        config = aiSettings,
                    )
                }
                val idx = allRecipes.indexOfFirst { it.id == target.id }
                if (idx >= 0) {
                    allRecipes[idx] = updated
                    if (updated.sourceType != RecipeSourceType.BUILTIN) {
                        store.saveCustomRecipes(allRecipes)
                    }
                }
                showToast("AI 已按「${equipmentProfile.shortSummary}」重新校准本菜参考时长与火候")
            } catch (e: Throwable) {
                showToast("AI 校准失败：${e.message ?: "请检查网络"}")
            } finally {
                isRecalibratingTiming = false
            }
        }
    }

    fun deleteCustomRecipe(recipeId: String) {
        val target = allRecipes.firstOrNull { it.id == recipeId } ?: return
        if (target.id in SampleRecipes.builtinIds || target.sourceType == RecipeSourceType.BUILTIN) return
        allRecipes.removeAll { it.id == recipeId }
        selectedRecipeIds.remove(recipeId)
        store.saveSelectedRecipeIds(selectedRecipeIds.toList())
        if (activeGuideRecipeId == recipeId) {
            activeGuideRecipeId = selectedRecipeIds.firstOrNull().orEmpty()
        }
        store.saveCustomRecipes(allRecipes)
        showToast("已移除《${target.title}》")
    }

    fun clearBilibiliCandidates() {
        bilibiliCandidates.clear()
    }

    fun searchOrImportExternalTutorial(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            showToast("请输入菜名，或粘贴 B站 / 下厨房 / 小红书链接")
            return
        }
        scope.launch {
            isBusyLoading = true
            loadingMessage = "正在识别菜谱来源…"
            try {
                val webUrl = WebRecipeParser.extractFirstNonBilibiliUrl(trimmed)
                if (webUrl != null) {
                    loadingMessage = "AI 正在解析${WebRecipeParser.detectPlatformLabel(webUrl)}与食材…"
                    val recipe = withContext(Dispatchers.IO) {
                        val scraped = WebRecipeParser.fetchAndScrape(webUrl)
                        LlmRecipeClient.generateRecipeFromWebPage(
                            scraped = scraped,
                            config = aiSettings,
                            equipment = equipmentProfile,
                        )
                    }
                    addAndActivateRecipe(recipe, jumpToGuide = true)
                    return@launch
                }

                val directBvid = withContext(Dispatchers.IO) {
                    BilibiliGuideClient.extractDirectBvidOrNull(trimmed)
                }
                if (directBvid != null) {
                    importBilibiliVideoByBvidInternal(directBvid)
                    return@launch
                }

                loadingMessage = "正在为你甄选实操教学视频…"
                val candidates = withContext(Dispatchers.IO) {
                    val refined = LlmRecipeClient.refineSearchKeyword(trimmed, aiSettings)
                    val localFiltered = BilibiliGuideClient.searchCookingCandidates(refined, maxResults = 8)
                    LlmRecipeClient.curateBilibiliCandidates(refined, localFiltered, aiSettings)
                }
                bilibiliCandidates.clear()
                bilibiliCandidates.addAll(candidates)
                showToast("找到 ${candidates.size} 个实操视频教程，轻捏即可导入跟做")
            } catch (e: Throwable) {
                showToast("检索失败：${e.message ?: "请检查网络"}")
            } finally {
                isBusyLoading = false
                loadingMessage = ""
            }
        }
    }

    fun importBilibiliCandidate(bvid: String) {
        scope.launch {
            isBusyLoading = true
            try {
                importBilibiliVideoByBvidInternal(bvid)
            } catch (e: Throwable) {
                showToast("解析视频教程失败：${e.message ?: "请稍后重试"}")
            } finally {
                isBusyLoading = false
                loadingMessage = ""
            }
        }
    }

    private suspend fun importBilibiliVideoByBvidInternal(bvid: String) {
        loadingMessage = "AI 正在提炼真实菜名、食材清单与步骤…"
        val recipe = withContext(Dispatchers.IO) {
            val ctx = BilibiliGuideClient.fetchVideoContext(bvid)
            LlmRecipeClient.extractRecipeFromVideoContext(
                ctx = ctx,
                config = aiSettings,
                equipment = equipmentProfile,
            )
        }
        bilibiliCandidates.clear()
        addAndActivateRecipe(recipe, jumpToGuide = true)
    }

    fun generateAiCustomRecipe(userPrompt: String) {
        val clean = userPrompt.trim()
        if (clean.isEmpty()) {
            showToast("请输入想做的菜名或口味偏好")
            return
        }
        if (!aiSettings.isChatConfigured) {
            showToast("请先在「设置」中填入大模型 API Key")
            selectedTabIndex = MainNavTab.SETTINGS.ordinal
            return
        }
        scope.launch {
            isBusyLoading = true
            loadingMessage = "AI 大厨正在定制《$clean》并实时绘制菜品图…"
            try {
                val recipe = withContext(Dispatchers.IO) {
                    LlmRecipeClient.generateCustomRecipe(
                        userPrompt = clean,
                        config = aiSettings,
                        equipment = equipmentProfile,
                        imageCacheDir = store.imageCacheDir,
                    )
                }
                addAndActivateRecipe(recipe, jumpToGuide = true)
            } catch (e: Throwable) {
                showToast("生成失败：${e.message ?: "请检查模型配置"}")
            } finally {
                isBusyLoading = false
                loadingMessage = ""
            }
        }
    }

    suspend fun resolveVideoStreamForRecipe(
        recipe: Recipe,
        forceRefresh: Boolean = false,
    ): Result<BilibiliStreamInfo> {
        val bvid = recipe.bvid ?: return Result.failure(IllegalArgumentException("非视频菜谱"))
        if (!forceRefresh) {
            val cached = streamCache[bvid]
            if (cached != null && (SystemClock.elapsedRealtime() - cached.fetchedAtMs) < STREAM_CACHE_TTL_MS) {
                return Result.success(cached.info)
            }
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val cid = recipe.cid ?: BilibiliGuideClient.fetchVideoContext(bvid).cid
                BilibiliGuideClient.resolveMp4Stream(bvid, cid)
            }.onSuccess { info ->
                withContext(Dispatchers.Main) {
                    streamCache[bvid] = CachedStreamEntry(info, SystemClock.elapsedRealtime())
                }
            }
        }
    }

    fun askCopilotQuestion(question: String) {
        val recipe = activeGuideRecipe ?: return
        val step = activeGuideStep ?: return
        val cleanQ = question.trim()
        if (cleanQ.isEmpty() || isCopilotBusy) return

        scope.launch {
            isCopilotBusy = true
            copilotStreamingDraft = ""
            try {
                val answer = withContext(Dispatchers.IO) {
                    LlmRecipeClient.askInStepCopilot(
                        recipe = recipe,
                        currentStep = step,
                        question = cleanQ,
                        config = aiSettings,
                        equipment = equipmentProfile,
                        onStreamingPreview = { draft ->
                            scope.launch { copilotStreamingDraft = draft }
                        },
                    )
                }
                copilotHistory.add(
                    0,
                    CopilotQaTurn(
                        question = cleanQ,
                        answer = answer,
                        recipeTitle = recipe.title,
                        stepTitle = step.title,
                    ),
                )
            } catch (e: Throwable) {
                copilotHistory.add(
                    0,
                    CopilotQaTurn(
                        question = cleanQ,
                        answer = "暂时无法连接大厨服务：${e.message?.take(60)}",
                        recipeTitle = recipe.title,
                        stepTitle = step.title,
                    ),
                )
            } finally {
                isCopilotBusy = false
                copilotStreamingDraft = ""
            }
        }
    }

    fun recordCookingCheckIn(notes: String = "") {
        val dishes = selectedRecipes.ifEmpty { listOfNotNull(activeGuideRecipe) }
        if (dishes.isEmpty()) {
            showToast("请先选择一道菜谱再打卡")
            return
        }
        val plan = CookingScheduler.buildSchedule(dishes)
        val record = CookingHistoryRecord(
            id = "checkin_${System.currentTimeMillis()}",
            recipeTitles = dishes.map { it.title },
            completedAtEpochMs = System.currentTimeMillis(),
            elapsedMinutes = (plan.parallelTotalSeconds / 60).coerceAtLeast(1),
            savedParallelSeconds = plan.savedSeconds,
            notes = notes.ifBlank { "完成空间烹饪打卡" },
        )
        cookingHistory.add(0, record)
        store.saveCookingHistory(cookingHistory.toList())
        showToast("出锅打卡成功 · ${record.recipeTitles.joinToString(" + ")}")
    }

    private fun addAndActivateRecipe(recipe: Recipe, jumpToGuide: Boolean) {
        allRecipes.removeAll { it.id == recipe.id }
        allRecipes.add(0, recipe)
        stepIndexByRecipe[recipe.id] = 0
        if (recipe.id !in selectedRecipeIds) {
            selectedRecipeIds.add(recipe.id)
            store.saveSelectedRecipeIds(selectedRecipeIds.toList())
        }
        activeGuideRecipeId = recipe.id
        store.saveCustomRecipes(allRecipes)
        showToast("已导入《${recipe.title}》（${recipe.ingredients.size} 项食材 · ${recipe.steps.size} 步）")
        if (jumpToGuide) {
            selectedTabIndex = MainNavTab.GUIDE.ordinal
        }
    }

    private fun startMonotonicTimerTicker() {
        scope.launch {
            while (isActive) {
                refreshTimersNow()
                delay(250L)
            }
        }
    }

    private fun refreshTimersNow() {
        val (items, alerts) = timerEngine.tick()
        activeTimers.clear()
        activeTimers.addAll(items)
        if (alerts.isNotEmpty()) {
            val latest = alerts.last()
            activeAlertDialogEvent = latest
            if (isSoundAlertEnabled) {
                soundPlayer.playTimerChime(
                    timerId = latest.timerId,
                    isOvertimeRepeat = latest.isOvertimeRepeat,
                )
            }
        }
    }
}

object CookingSession {
    @Volatile
    private var instance: CookingStateHolder? = null

    fun getOrCreate(context: Context): CookingStateHolder {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: CookingStateHolder(context.applicationContext).also { instance = it }
        }
    }
}
