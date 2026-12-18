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
import com.pico.cookassistant.domain.TimeFormat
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
import com.pico.cookassistant.domain.timer.TimerRiskStatus
import com.pico.spatial.core.ecs.Entity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class MainNavTab(val title: String) {
    RECIPES("菜谱"),
    GUIDE("跟做"),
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
    val userCustomized: Boolean = false,
)

class CookingStateHolder(context: Context) {
    private val appContext = context.applicationContext
    val store = LocalRecipeStore(appContext)
    val soundPlayer = AlertSoundPlayer(appContext)
    val timerEngine = MultiTimerEngine { SystemClock.elapsedRealtime() }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var toastDismissJob: Job? = null
    private var activeLoadingJob: Job? = null

    // Navigation & container state
    var selectedTabIndex by mutableIntStateOf(0)
    var isSideWingExpanded by mutableStateOf(false)
    var isPrepWingExpanded by mutableStateOf(false)
    var sideWingMode by mutableStateOf(SideWingMode.TIMER)
    var isInMrStage by mutableStateOf(false)
    var mrStepSubTabIndex by mutableIntStateOf(0) // 0 = 当前步骤, 1 = 食材清单

    // Recipes & multi-dish menu + active focus dish
    val allRecipes = mutableStateListOf<Recipe>()
    val selectedRecipeIds = mutableStateListOf<String>()
    var activeGuideRecipeId by mutableStateOf("")
    val stepIndexByRecipe = mutableStateMapOf<String, Int>()
    var detailSheetRecipeId by mutableStateOf<String?>(null)

    // Prep checklist persistence
    val checkedPrepKeys = mutableStateListOf<String>()

    // Dynamic search / import / AI state
    var isBusyLoading by mutableStateOf(false)
    var isRecalibratingTiming by mutableStateOf(false)
    var loadingMessage by mutableStateOf("")
    var statusBannerMessage by mutableStateOf("")
    var toastUndoLabel by mutableStateOf<String?>(null)
    var toastUndoAction by mutableStateOf<(() -> Unit)?>(null)

    // Global Cooking Pause & Completion states (shared seamlessly across Planar & MR)
    var isCookingSessionPaused by mutableStateOf(false)
    private val pausedBySessionTimerIds = LinkedHashSet<String>()
    var completedSummaryRecord by mutableStateOf<CookingHistoryRecord?>(null)

    private data class CachedStreamEntry(
        val info: BilibiliStreamInfo,
        val fetchedAtMs: Long,
    )

    companion object {
        private const val STREAM_CACHE_TTL_MS = 45L * 60L * 1000L
        private const val MAX_MENU_RECIPES = 6
        const val MAX_MR_CLOCK_SLOTS = 4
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

    // Timers, fixed MR 3D clock slot bindings & ringing dialog state
    val activeTimers = mutableStateListOf<KitchenTimerItem>()
    val mrClockSlotTimerIds = mutableStateListOf<String?>(null, null, null, null)
    var activeAlertDialogEvent by mutableStateOf<TimerAlertEvent?>(null)
    var isSoundAlertEnabled by mutableStateOf(true)
    var customTimerDraftSeconds by mutableIntStateOf(180)
    var customTimerDraftLabel by mutableStateOf("灶台计时")

    // MR spatial workspace state & pose persistence across MR re-entries
    var isPlaneSenseEnabled by mutableStateOf(true)
    var isMrWallSnapEnabled by mutableStateOf(false)
    var isMrLayoutLocked by mutableStateOf(false)
    var isMrHandGestureEnabled by mutableStateOf(true)
    var isMrHandPermissionGranted by mutableStateOf(false)
    var hasSeenMrGestureGuide by mutableStateOf(false)
    var isMrGestureGuideVisible by mutableStateOf(false)
    var hasCompletedAppOnboarding by mutableStateOf(false)
    var isAppOnboardingVisible by mutableStateOf(false)
    val mrExpandedClockSlots = mutableStateListOf<Int>()
    var mrVideoScale by mutableFloatStateOf(1.10f)
    var mrStepScale by mutableFloatStateOf(1.00f)
    var mrDetectedPlaneCount by mutableIntStateOf(0)
    var mrStepWallDocked by mutableStateOf(false)
    var mrVideoWallDocked by mutableStateOf(false)
    val mrSavedPoses = LinkedHashMap<String, SavedMrPose>()
    var mrSurfaceSnapFeedback by mutableStateOf("已就绪")
    var mrResetLayoutToken by mutableIntStateOf(0)
    var mrSummonPanelsToken by mutableIntStateOf(0)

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
        val persistedSelected = store.loadSelectedRecipeIds()
            .filter { it in validIds }
            .distinct()
            .take(1)
        selectedRecipeIds.addAll(persistedSelected)
        activeGuideRecipeId = persistedSelected.firstOrNull().orEmpty()

        checkedPrepKeys.addAll(store.loadCheckedPrepItems())
        aiSettings = store.loadAiSettings()
        equipmentProfile = store.loadEquipmentProfile()
        isSoundAlertEnabled = store.loadSoundEnabled()
        cookingHistory.addAll(store.loadCookingHistory())
        hasSeenMrGestureGuide = store.loadHasSeenMrGestureGuide()
        isMrGestureGuideVisible = !hasSeenMrGestureGuide
        hasCompletedAppOnboarding = store.loadHasCompletedAppOnboarding()
        isAppOnboardingVisible = !hasCompletedAppOnboarding
        loadPersistedMrPoses()

        startMonotonicTimerTicker()
        backfillMissingRecipeCoversInBackground()
    }

    fun toggleMrClockExpanded(slot: Int) {
        if (slot in mrExpandedClockSlots) {
            mrExpandedClockSlots.remove(slot)
        } else {
            mrExpandedClockSlots.add(slot)
        }
    }

    fun dismissMrGestureGuide() {
        isMrGestureGuideVisible = false
        if (!hasSeenMrGestureGuide) {
            hasSeenMrGestureGuide = true
            store.saveHasSeenMrGestureGuide(true)
        }
    }

    fun showMrGestureGuide() {
        isMrGestureGuideVisible = true
    }

    fun completeAppOnboarding() {
        isAppOnboardingVisible = false
        if (!hasCompletedAppOnboarding) {
            hasCompletedAppOnboarding = true
            store.saveHasCompletedAppOnboarding(true)
        }
    }

    fun reopenAppOnboarding() {
        isAppOnboardingVisible = true
    }

    fun persistMrSavedPoses() {
        val arr = JSONArray()
        mrSavedPoses.forEach { (key, pose) ->
            arr.put(
                JSONObject()
                    .put("key", key)
                    .put("x", pose.x.toDouble())
                    .put("y", pose.y.toDouble())
                    .put("z", pose.z.toDouble())
                    .put("yaw", pose.yawDegrees.toDouble())
                    .put("scale", pose.scale.toDouble())
                    .put("docked", pose.dockedToSurface)
                    .put("custom", pose.userCustomized),
            )
        }
        store.saveMrSavedPosesRaw(arr.toString())
    }

    private fun loadPersistedMrPoses() {
        val raw = store.loadMrSavedPosesRaw()
        if (raw.isBlank()) return
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = obj.optString("key")
                if (key.isBlank()) continue
                mrSavedPoses[key] = SavedMrPose(
                    x = obj.optDouble("x", 0.0).toFloat(),
                    y = obj.optDouble("y", 1.35).toFloat(),
                    z = obj.optDouble("z", -1.15).toFloat(),
                    yawDegrees = obj.optDouble("yaw", 0.0).toFloat(),
                    scale = obj.optDouble("scale", 1.0).toFloat(),
                    dockedToSurface = obj.optBoolean("docked", false),
                    userCustomized = obj.optBoolean("custom", false),
                )
            }
        }
    }

    fun ensureActiveRecipeForMr(): Recipe? {
        activeGuideRecipe?.let { return it }
        val first = allRecipes.firstOrNull() ?: return null
        selectedRecipeIds.clear()
        selectedRecipeIds.add(first.id)
        store.saveSelectedRecipeIds(listOf(first.id))
        activeGuideRecipeId = first.id
        showToast("已为你载入教程《${first.title}》")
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
        val label = if (next < 1.0f) "0.75× 慢放" else "${next}× 播放"
        showToast("教程倍速：$label", 2200L)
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
                        allRecipes[idx] = current.copy(coverUrlOrPath = aiCover)
                        changed = true
                    }
                }
            }
            if (changed) {
                scope.launch(Dispatchers.IO) { store.saveCustomRecipes(allRecipes.toList()) }
            }
        }
    }

    fun showToast(
        message: String,
        durationMs: Long = 3500L,
        undoLabel: String? = null,
        onUndo: (() -> Unit)? = null,
    ) {
        statusBannerMessage = message
        toastUndoLabel = if (onUndo != null) (undoLabel ?: "撤销") else null
        toastUndoAction = onUndo
        toastDismissJob?.cancel()
        if (message.isNotBlank()) {
            toastDismissJob = scope.launch {
                delay(durationMs)
                if (statusBannerMessage == message) {
                    dismissToast()
                }
            }
        }
    }

    fun triggerToastUndo() {
        val action = toastUndoAction ?: return
        dismissToast()
        action()
    }

    fun dismissToast() {
        toastDismissJob?.cancel()
        statusBannerMessage = ""
        toastUndoLabel = null
        toastUndoAction = null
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
            it.status != TimerRiskStatus.COMPLETED || !it.acknowledged
        }

    val soonestActiveTimer: KitchenTimerItem?
        get() = activeTimers.firstOrNull { it.isRinging }
            ?: activeTimers.filter { it.status == TimerRiskStatus.RUNNING || it.status == TimerRiskStatus.OVERTIME }
                .minByOrNull { it.remainingMillis }
            ?: activeTimers.firstOrNull()

    fun toggleMenuRecipe(recipeId: String) {
        val recipe = allRecipes.firstOrNull { it.id == recipeId } ?: return
        if (recipeId in selectedRecipeIds) {
            selectedRecipeIds.remove(recipeId)
            if (activeGuideRecipeId == recipeId) {
                activeGuideRecipeId = selectedRecipeIds.firstOrNull().orEmpty()
            }
            store.saveSelectedRecipeIds(selectedRecipeIds.toList())
            showToast("已从今日菜单移出《${recipe.title}》", 2400L)
        } else {
            if (selectedRecipeIds.size >= MAX_MENU_RECIPES) {
                showToast("今日菜单最多同时排程 $MAX_MENU_RECIPES 道菜")
                return
            }
            selectedRecipeIds.add(recipeId)
            if (activeGuideRecipeId.isBlank()) {
                activeGuideRecipeId = recipeId
            }
            store.saveSelectedRecipeIds(selectedRecipeIds.toList())
            showToast("已加入今日菜单《${recipe.title}》（共 ${selectedRecipeIds.size} 道）", 2400L)
        }
    }

    fun toggleSelectRecipe(recipeId: String) = toggleMenuRecipe(recipeId)

    fun removeRecipeFromMenu(recipeId: String) {
        if (selectedRecipeIds.remove(recipeId)) {
            if (activeGuideRecipeId == recipeId) {
                activeGuideRecipeId = selectedRecipeIds.firstOrNull().orEmpty()
            }
            store.saveSelectedRecipeIds(selectedRecipeIds.toList())
        }
    }

    fun clearSelectedMenu() {
        val prev = selectedRecipeIds.toList()
        val prevActive = activeGuideRecipeId
        selectedRecipeIds.clear()
        activeGuideRecipeId = ""
        store.saveSelectedRecipeIds(emptyList())
        showToast(
            message = "已清空今日菜单",
            durationMs = 4500L,
            undoLabel = "撤销",
            onUndo = {
                selectedRecipeIds.clear()
                selectedRecipeIds.addAll(prev)
                activeGuideRecipeId = prevActive
                store.saveSelectedRecipeIds(prev)
            },
        )
    }

    fun switchActiveGuideRecipe(recipeId: String) {
        allRecipes.firstOrNull { it.id == recipeId } ?: return
        selectedRecipeIds.clear()
        selectedRecipeIds.add(recipeId)
        store.saveSelectedRecipeIds(listOf(recipeId))
        activeGuideRecipeId = recipeId
        completedSummaryRecord = null
        val step = activeGuideStep
        if (step?.videoTimestampSeconds != null) {
            seekVideoToSeconds(step.videoTimestampSeconds)
        }
    }

    /**
     * Opens a recipe for cooking while preserving its existing step progress unless [stepIndex] is specified.
     */
    fun openRecipeForCooking(
        recipeId: String,
        stepIndex: Int? = null,
        switchToGuideTab: Boolean = true,
    ) {
        val recipe = allRecipes.firstOrNull { it.id == recipeId } ?: return
        selectedRecipeIds.clear()
        selectedRecipeIds.add(recipeId)
        store.saveSelectedRecipeIds(listOf(recipeId))
        activeGuideRecipeId = recipeId
        completedSummaryRecord = null
        isCookingSessionPaused = false
        val targetIndex = (stepIndex ?: (stepIndexByRecipe[recipeId] ?: 0))
            .coerceIn(0, (recipe.steps.size - 1).coerceAtLeast(0))
        stepIndexByRecipe[recipeId] = targetIndex
        recipe.steps.getOrNull(targetIndex)?.videoTimestampSeconds?.let { ts ->
            seekVideoToSeconds(ts)
        }
        if (switchToGuideTab) {
            selectedTabIndex = MainNavTab.GUIDE.ordinal
        }
    }

    fun jumpToRecipeStep(recipeId: String, stepIndex: Int, switchToGuideTab: Boolean = false) {
        openRecipeForCooking(recipeId = recipeId, stepIndex = stepIndex, switchToGuideTab = switchToGuideTab)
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
        val targetId = activeGuideRecipe?.id ?: return
        val prefix = "$targetId::"
        checkedPrepKeys.removeAll { it.startsWith(prefix) }
        store.saveCheckedPrepItems(checkedPrepKeys.toSet())
        showToast("已重置当前备料勾选", 2400L)
    }

    fun findTimerForStep(recipeId: String?, stepIndex: Int?): KitchenTimerItem? {
        if (recipeId.isNullOrBlank() || stepIndex == null) return null
        return activeTimers.firstOrNull { it.recipeId == recipeId && it.stepIndex == stepIndex }
    }

    fun startCurrentStepTimer(
        durationOverrideSeconds: Int? = null,
        potZoneOverride: String? = null,
    ) {
        val recipe = activeGuideRecipe
        val step = activeGuideStep
        val existing = findTimerForStep(recipe?.id, step?.index)
        if (existing != null) {
            if (existing.status == TimerRiskStatus.PAUSED) {
                togglePauseTimer(existing.id)
                showToast("已继续「${existing.label}」计时", 2200L)
            } else {
                showToast("该步骤正在计时（余 ${TimeFormat.formatClock(existing.remainingSeconds)}）", 2400L)
            }
            return
        }
        val targetDuration = (durationOverrideSeconds ?: step?.durationSeconds ?: customTimerDraftSeconds)
            .coerceIn(10, 7200)
        val label = if (recipe != null && step != null) {
            "${recipe.title} · ${step.title}"
        } else {
            customTimerDraftLabel.ifBlank { "灶台自定义计时" }
        }
        startNamedTimer(
            label = label,
            durationSeconds = targetDuration,
            recipeId = recipe?.id,
            stepIndex = step?.index,
            potZoneLabel = potZoneOverride,
        )
    }

    fun startTimerInMrSlot(
        slotIndex: Int,
        label: String,
        durationSeconds: Int,
        potZoneLabel: String? = null,
    ): String {
        val id = startNamedTimerInternal(
            label = label,
            durationSeconds = durationSeconds,
            recipeId = null,
            stepIndex = null,
            potZoneLabel = potZoneLabel,
            preferredMrSlot = slotIndex.coerceIn(0, MAX_MR_CLOCK_SLOTS - 1),
        )
        return id
    }

    fun startNamedTimer(
        label: String,
        durationSeconds: Int,
        recipeId: String? = null,
        stepIndex: Int? = null,
        potZoneLabel: String? = null,
    ): String = startNamedTimerInternal(
        label = label,
        durationSeconds = durationSeconds,
        recipeId = recipeId,
        stepIndex = stepIndex,
        potZoneLabel = potZoneLabel,
        preferredMrSlot = null,
    )

    private fun startNamedTimerInternal(
        label: String,
        durationSeconds: Int,
        recipeId: String?,
        stepIndex: Int?,
        potZoneLabel: String?,
        preferredMrSlot: Int?,
    ): String {
        val safeSeconds = durationSeconds.coerceIn(10, 7200)
        val id = timerEngine.startTimer(
            label = label,
            durationSeconds = safeSeconds,
            recipeId = recipeId,
            stepIndex = stepIndex,
            potZoneLabel = potZoneLabel,
        )
        val targetSlot = when {
            preferredMrSlot != null && preferredMrSlot in mrClockSlotTimerIds.indices -> preferredMrSlot
            else -> mrClockSlotTimerIds.indexOfFirst { slotTimerId ->
                slotTimerId == null || activeTimers.none { it.id == slotTimerId }
            }
        }
        if (targetSlot in mrClockSlotTimerIds.indices) {
            mrClockSlotTimerIds[targetSlot] = id
        }
        refreshTimersNow()
        val durStr = TimeFormat.formatHumanDuration(safeSeconds)
        showToast("已启动计时 · $label（$durStr）", 2600L)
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

    fun resetTimer(timerId: String) {
        timerEngine.resetTimer(timerId)
        if (activeAlertDialogEvent?.timerId == timerId) {
            activeAlertDialogEvent = null
        }
        refreshTimersNow()
        showToast("已重置倒计时", 1800L)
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
        val snapshotItem = activeTimers.firstOrNull { it.id == timerId }
        val boundSlot = mrClockSlotTimerIds.indexOfFirst { it == timerId }
        soundPlayer.unbindTimerBeaconEntity(timerId)
        timerEngine.removeTimer(timerId)
        if (boundSlot >= 0) {
            mrClockSlotTimerIds[boundSlot] = null
        }
        if (activeAlertDialogEvent?.timerId == timerId) {
            activeAlertDialogEvent = null
        }
        refreshTimersNow()

        if (snapshotItem != null) {
            val restoreSec = snapshotItem.remainingSeconds.coerceAtLeast(10)
            showToast(
                message = "已移除「${snapshotItem.label}」",
                durationMs = 5000L,
                undoLabel = "撤销",
                onUndo = {
                    val restoredId = timerEngine.startTimer(
                        label = snapshotItem.label,
                        durationSeconds = restoreSec,
                        recipeId = snapshotItem.recipeId,
                        stepIndex = snapshotItem.stepIndex,
                        potZoneLabel = snapshotItem.potZoneLabel,
                    )
                    if (boundSlot in mrClockSlotTimerIds.indices && mrClockSlotTimerIds[boundSlot] == null) {
                        mrClockSlotTimerIds[boundSlot] = restoredId
                    } else {
                        val freeSlot = mrClockSlotTimerIds.indexOfFirst { it == null }
                        if (freeSlot >= 0) mrClockSlotTimerIds[freeSlot] = restoredId
                    }
                    refreshTimersNow()
                },
            )
        }
    }

    fun clearCompletedTimers() {
        val doneIds = activeTimers
            .filter { it.status == TimerRiskStatus.COMPLETED || it.status == TimerRiskStatus.OVERTIME }
            .map { it.id }
        doneIds.forEach { id ->
            soundPlayer.unbindTimerBeaconEntity(id)
            timerEngine.removeTimer(id)
            val idx = mrClockSlotTimerIds.indexOfFirst { it == id }
            if (idx >= 0) mrClockSlotTimerIds[idx] = null
        }
        activeAlertDialogEvent = null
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

    fun updateAiSettingsConfig(newConfig: AiSettingsConfig, silent: Boolean = false) {
        val normalized = newConfig.copy(enableStreaming = true)
        aiSettings = normalized
        store.saveAiSettings(normalized)
        if (!silent) {
            showToast("已保存设置 · ${normalized.providerPreset.displayName}", 2200L)
        }
    }

    fun updateEquipmentProfile(newProfile: KitchenEquipmentProfile) {
        equipmentProfile = newProfile
        store.saveEquipmentProfile(newProfile)
        showToast("已切换厨房设备 · ${newProfile.shortSummary}", 2200L)
    }

    // --- Global Pause / Resume / Completion ---

    fun pauseCookingSession() {
        if (isCookingSessionPaused) return
        pausedBySessionTimerIds.clear()
        activeTimers.forEach { item ->
            if (item.status == TimerRiskStatus.RUNNING) {
                timerEngine.togglePauseResume(item.id)
                pausedBySessionTimerIds.add(item.id)
            }
        }
        isVideoPausedRequested = true
        isCookingSessionPaused = true
        refreshTimersNow()
        showToast("已暂离暂停 · 运行中计时与视频已冻结", 2600L)
    }

    fun resumeCookingSession() {
        if (!isCookingSessionPaused) return
        pausedBySessionTimerIds.forEach { id ->
            val current = activeTimers.firstOrNull { it.id == id }
            if (current != null && current.status == TimerRiskStatus.PAUSED) {
                timerEngine.togglePauseResume(id)
            }
        }
        pausedBySessionTimerIds.clear()
        isVideoPausedRequested = false
        isCookingSessionPaused = false
        refreshTimersNow()
        showToast("欢迎回来 · 计时已恢复", 2200L)
    }

    fun exitCookingToRecipes() {
        isCookingSessionPaused = false
        pausedBySessionTimerIds.clear()
        isVideoPausedRequested = true
        selectedTabIndex = MainNavTab.RECIPES.ordinal
    }

    fun completeCurrentDishCheckIn(tasteNote: String = "") {
        val dish = activeGuideRecipe ?: selectedRecipes.firstOrNull()
        if (dish == null) {
            showToast("请先选择一道菜谱再打卡")
            return
        }
        val record = CookingHistoryRecord(
            id = "checkin_${System.currentTimeMillis()}",
            recipeTitles = listOf(dish.title),
            completedAtEpochMs = System.currentTimeMillis(),
            elapsedMinutes = (dish.computedTotalSeconds / 60).coerceAtLeast(1),
            savedParallelSeconds = 0,
            notes = tasteNote.ifBlank { "完成空间烹饪" },
        )
        cookingHistory.add(0, record)
        scope.launch(Dispatchers.IO) { store.saveCookingHistory(cookingHistory.toList()) }
        completedSummaryRecord = record
        isVideoPausedRequested = true
    }

    fun updateCompletedSummaryNote(tasteNote: String) {
        val current = completedSummaryRecord ?: return
        val updated = current.copy(notes = tasteNote)
        completedSummaryRecord = updated
        val idx = cookingHistory.indexOfFirst { it.id == current.id }
        if (idx >= 0) {
            cookingHistory[idx] = updated
            scope.launch(Dispatchers.IO) { store.saveCookingHistory(cookingHistory.toList()) }
        }
        showToast("已记录口味评价：$tasteNote", 2000L)
    }

    fun dismissCompletedSummary(
        clearFinishedTimers: Boolean = false,
    ) {
        val finishedId = activeGuideRecipe?.id
        completedSummaryRecord = null
        if (clearFinishedTimers) {
            clearCompletedTimers()
        }
        if (finishedId != null) {
            stepIndexByRecipe[finishedId] = 0
        }
        if (!isInMrStage) {
            selectedTabIndex = MainNavTab.RECIPES.ordinal
        }
    }

    fun recordCookingCheckIn(notes: String = "") {
        completeCurrentDishCheckIn(tasteNote = notes)
    }

    // --- Recipe Calibration, Deletion & Remote Import ---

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
                        withContext(Dispatchers.IO) { store.saveCustomRecipes(allRecipes.toList()) }
                    }
                }
                showToast("AI 已按「${equipmentProfile.shortSummary}」重算参考时长与火候")
            } catch (e: Throwable) {
                showToast("AI 校准失败：${e.message ?: "请检查网络"}")
            } finally {
                isRecalibratingTiming = false
            }
        }
    }

    fun deleteCustomRecipe(recipeId: String) {
        val idx = allRecipes.indexOfFirst { it.id == recipeId }
        if (idx < 0) return
        val target = allRecipes[idx]
        if (target.id in SampleRecipes.builtinIds || target.sourceType == RecipeSourceType.BUILTIN) return
        val wasSelected = recipeId in selectedRecipeIds
        val wasActive = activeGuideRecipeId == recipeId

        allRecipes.removeAt(idx)
        selectedRecipeIds.remove(recipeId)
        store.saveSelectedRecipeIds(selectedRecipeIds.toList())
        if (wasActive) {
            activeGuideRecipeId = selectedRecipeIds.firstOrNull().orEmpty()
        }
        scope.launch(Dispatchers.IO) { store.saveCustomRecipes(allRecipes.toList()) }

        showToast(
            message = "已移除《${target.title}》",
            durationMs = 5000L,
            undoLabel = "撤销",
            onUndo = {
                allRecipes.add(idx.coerceIn(0, allRecipes.size), target)
                if (wasSelected && target.id !in selectedRecipeIds) {
                    selectedRecipeIds.add(target.id)
                    store.saveSelectedRecipeIds(selectedRecipeIds.toList())
                }
                if (wasActive) activeGuideRecipeId = target.id
                scope.launch(Dispatchers.IO) { store.saveCustomRecipes(allRecipes.toList()) }
            },
        )
    }

    fun clearBilibiliCandidates() {
        bilibiliCandidates.clear()
    }

    fun cancelBusyLoading() {
        activeLoadingJob?.cancel()
        activeLoadingJob = null
        isBusyLoading = false
        loadingMessage = ""
        showToast("已取消当前加载", 2000L)
    }

    fun searchOrImportExternalTutorial(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            showToast("请输入菜名，或粘贴 B站 / 下厨房 / 小红书链接")
            return
        }
        activeLoadingJob?.cancel()
        activeLoadingJob = scope.launch {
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

                loadingMessage = "正在筛选实操视频教程…"
                val candidates = withContext(Dispatchers.IO) {
                    val refined = LlmRecipeClient.refineSearchKeyword(trimmed, aiSettings)
                    val localFiltered = BilibiliGuideClient.searchCookingCandidates(refined, maxResults = 8)
                    LlmRecipeClient.curateBilibiliCandidates(refined, localFiltered, aiSettings)
                }
                bilibiliCandidates.clear()
                bilibiliCandidates.addAll(candidates)
                showToast("找到 ${candidates.size} 个教程，点击即可导入", 2800L)
            } catch (_: CancellationException) {
            } catch (e: Throwable) {
                showToast("检索失败：${e.message ?: "请检查网络"}")
            } finally {
                isBusyLoading = false
                loadingMessage = ""
            }
        }
    }

    fun importBilibiliCandidate(bvid: String) {
        activeLoadingJob?.cancel()
        activeLoadingJob = scope.launch {
            isBusyLoading = true
            try {
                importBilibiliVideoByBvidInternal(bvid)
            } catch (_: CancellationException) {
            } catch (e: Throwable) {
                showToast("解析视频教程失败：${e.message ?: "请稍后重试"}")
            } finally {
                isBusyLoading = false
                loadingMessage = ""
            }
        }
    }

    private suspend fun importBilibiliVideoByBvidInternal(bvid: String) {
        loadingMessage = "AI 正在提炼菜名、食材克数与步骤…"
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
        activeLoadingJob?.cancel()
        activeLoadingJob = scope.launch {
            isBusyLoading = true
            loadingMessage = "AI 大厨正在定制《$clean》菜谱结构…"
            try {
                val recipe = withContext(Dispatchers.IO) {
                    LlmRecipeClient.generateCustomRecipe(
                        userPrompt = clean,
                        config = aiSettings,
                        equipment = equipmentProfile,
                        imageCacheDir = store.imageCacheDir,
                        deferCoverGeneration = true,
                    )
                }
                addAndActivateRecipe(recipe, jumpToGuide = true)
                // Generate AI dish cover asynchronously in background without blocking entry
                launch {
                    val aiCover = withContext(Dispatchers.IO) {
                        LlmRecipeClient.generateOrFallbackAiDishCover(
                            dishTitle = recipe.title,
                            recipeId = recipe.id,
                            imageCacheDir = store.imageCacheDir,
                        )
                    }
                    if (aiCover.isNotBlank() && aiCover != recipe.coverUrlOrPath) {
                        val idx = allRecipes.indexOfFirst { it.id == recipe.id }
                        if (idx >= 0) {
                            allRecipes[idx] = allRecipes[idx].copy(coverUrlOrPath = aiCover)
                            withContext(Dispatchers.IO) { store.saveCustomRecipes(allRecipes.toList()) }
                        }
                    }
                }
            } catch (_: CancellationException) {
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

    private fun addAndActivateRecipe(recipe: Recipe, jumpToGuide: Boolean) {
        allRecipes.removeAll { it.id == recipe.id }
        allRecipes.add(0, recipe)
        stepIndexByRecipe[recipe.id] = 0
        selectedRecipeIds.clear()
        selectedRecipeIds.add(recipe.id)
        store.saveSelectedRecipeIds(listOf(recipe.id))
        activeGuideRecipeId = recipe.id
        completedSummaryRecord = null
        scope.launch(Dispatchers.IO) { store.saveCustomRecipes(allRecipes.toList()) }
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
        if (activeTimers.isEmpty() && items.isEmpty()) {
            return
        }

        // Differential 1Hz update: only mutate activeTimers when visible second, status, or ack actually changed
        if (activeTimers.size != items.size) {
            activeTimers.clear()
            activeTimers.addAll(items)
        } else {
            for (i in items.indices) {
                val old = activeTimers[i]
                val next = items[i]
                val changed = old.id != next.id ||
                    old.remainingSeconds != next.remainingSeconds ||
                    old.status != next.status ||
                    old.acknowledged != next.acknowledged ||
                    old.totalDurationSeconds != next.totalDurationSeconds ||
                    old.label != next.label
                if (changed) {
                    activeTimers[i] = next
                }
            }
        }

        // Clean up any stale MR slot pointers whose timers no longer exist
        for (slot in mrClockSlotTimerIds.indices) {
            val slotId = mrClockSlotTimerIds[slot]
            if (slotId != null && items.none { it.id == slotId }) {
                mrClockSlotTimerIds[slot] = null
            }
        }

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
