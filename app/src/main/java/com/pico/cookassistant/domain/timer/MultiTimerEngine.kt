package com.pico.cookassistant.domain.timer

import kotlin.math.ceil

enum class TimerRiskStatus {
    RUNNING,
    PAUSED,
    COMPLETED,
    OVERTIME,
}

data class TimerAlertEvent(
    val timerId: String,
    val label: String,
    val recipeId: String?,
    val isOvertimeRepeat: Boolean,
    val overtimeSeconds: Int,
)

data class KitchenTimerItem(
    val id: String,
    val label: String,
    val totalDurationSeconds: Int,
    val remainingMillis: Long,
    val status: TimerRiskStatus,
    val acknowledged: Boolean,
    val recipeId: String? = null,
    val stepIndex: Int? = null,
    val potZoneLabel: String = "主灶区",
) {
    /**
     * Positive while counting down (1..total), 0 at completion, negative (-1, -2, ...) in overtime.
     */
    val remainingSeconds: Int
        get() = if (remainingMillis >= 0L) {
            ceil(remainingMillis / 1000.0).toInt()
        } else {
            (remainingMillis / 1000L).toInt()
        }

    val isWarningSoon: Boolean
        get() = (status == TimerRiskStatus.RUNNING || status == TimerRiskStatus.PAUSED) &&
            remainingSeconds in 1..30

    val isRinging: Boolean
        get() = !acknowledged && (status == TimerRiskStatus.COMPLETED || status == TimerRiskStatus.OVERTIME)

    val progressFraction: Float
        get() {
            if (totalDurationSeconds <= 0) return 1f
            val totalMs = totalDurationSeconds * 1000f
            return (1f - (remainingMillis.coerceIn(0L, totalMs.toLong()) / totalMs)).coerceIn(0f, 1f)
        }
}

/**
 * Monotonic-clock concurrent multi-pot timer engine.
 * - Supports unlimited named timers, pause/resume, anytime +60s (auto-restarts countdown even from OVERTIME),
 *   alarm acknowledgement, and removal.
 * - 3-tier risk state machine:
 *   1..30s -> [KitchenTimerItem.isWarningSoon]
 *   0s     -> [TimerRiskStatus.COMPLETED] (initial chime)
 *   < 0s   -> [TimerRiskStatus.OVERTIME] (+MM:SS overtime count + urgent repeat alert every 15 seconds until acknowledged)
 */
class MultiTimerEngine(
    private val clockMsProvider: () -> Long,
) {
    companion object {
        const val OVERTIME_REPEAT_INTERVAL_MS = 15_000L
    }

    private data class MutableTimerRecord(
        val id: String,
        val label: String,
        var totalDurationSeconds: Int,
        var targetEndRealtimeMs: Long,
        var pausedRemainingMs: Long?,
        var acknowledged: Boolean,
        var initialCompletionFired: Boolean,
        var lastRepeatAlertOvertimeBucket: Long,
        val recipeId: String?,
        val stepIndex: Int?,
        val potZoneLabel: String,
    )

    private val records = LinkedHashMap<String, MutableTimerRecord>()
    private var nextIdCounter = 1

    @Synchronized
    fun startTimer(
        label: String,
        durationSeconds: Int,
        recipeId: String? = null,
        stepIndex: Int? = null,
        potZoneLabel: String? = null,
        customId: String? = null,
    ): String {
        val now = clockMsProvider()
        val safeSec = durationSeconds.coerceAtLeast(1)
        val id = customId ?: "timer_${nextIdCounter++}"
        val zone = potZoneLabel ?: assignDefaultPotZone(records.size)
        records[id] = MutableTimerRecord(
            id = id,
            label = label.ifBlank { "厨房计时" },
            totalDurationSeconds = safeSec,
            targetEndRealtimeMs = now + safeSec * 1000L,
            pausedRemainingMs = null,
            acknowledged = false,
            initialCompletionFired = false,
            lastRepeatAlertOvertimeBucket = 0L,
            recipeId = recipeId,
            stepIndex = stepIndex,
            potZoneLabel = zone,
        )
        return id
    }

    @Synchronized
    fun togglePauseResume(timerId: String) {
        val rec = records[timerId] ?: return
        val now = clockMsProvider()
        val pausedMs = rec.pausedRemainingMs
        if (pausedMs != null) {
            rec.targetEndRealtimeMs = now + pausedMs
            rec.pausedRemainingMs = null
        } else {
            val rem = rec.targetEndRealtimeMs - now
            if (rem > 0L) {
                rec.pausedRemainingMs = rem
            }
        }
    }

    @Synchronized
    fun addSeconds(timerId: String, extraSeconds: Int = 60) {
        val rec = records[timerId] ?: return
        val now = clockMsProvider()
        val extraMs = extraSeconds * 1000L
        val minRemainingMs = if (extraSeconds < 0) 5_000L else 1_000L
        val pausedMs = rec.pausedRemainingMs
        if (pausedMs != null) {
            val updated = (pausedMs.coerceAtLeast(0L) + extraMs).coerceAtLeast(minRemainingMs)
            rec.pausedRemainingMs = updated
            val updatedSec = (updated / 1000L).toInt().coerceAtLeast(1)
            rec.totalDurationSeconds = if (extraSeconds > 0) {
                maxOf(rec.totalDurationSeconds + extraSeconds, updatedSec, 1)
            } else {
                maxOf(rec.totalDurationSeconds, updatedSec, 1)
            }
        } else {
            val currentRem = rec.targetEndRealtimeMs - now
            val wasExpired = currentRem <= 0L
            val baseRem = if (wasExpired) 0L else currentRem
            val newRem = (baseRem + extraMs).coerceAtLeast(minRemainingMs)
            rec.targetEndRealtimeMs = now + newRem
            val newRemSec = (newRem / 1000L).toInt().coerceAtLeast(1)
            rec.totalDurationSeconds = when {
                wasExpired -> newRemSec
                extraSeconds > 0 -> maxOf(rec.totalDurationSeconds + extraSeconds, newRemSec, 1)
                else -> maxOf(rec.totalDurationSeconds, newRemSec, 1)
            }
        }
        // Reset alarm flags since countdown is active again
        rec.acknowledged = false
        rec.initialCompletionFired = false
        rec.lastRepeatAlertOvertimeBucket = 0L
    }

    @Synchronized
    fun resetTimer(timerId: String) {
        val rec = records[timerId] ?: return
        val now = clockMsProvider()
        val safeSec = rec.totalDurationSeconds.coerceAtLeast(1)
        rec.targetEndRealtimeMs = now + safeSec * 1000L
        rec.pausedRemainingMs = null
        rec.acknowledged = false
        rec.initialCompletionFired = false
        rec.lastRepeatAlertOvertimeBucket = 0L
    }

    @Synchronized
    fun acknowledgeAlarm(timerId: String) {
        records[timerId]?.acknowledged = true
    }

    @Synchronized
    fun acknowledgeAllAlarms() {
        records.values.forEach { rec ->
            if (rec.initialCompletionFired) {
                rec.acknowledged = true
            }
        }
    }

    @Synchronized
    fun removeTimer(timerId: String) {
        records.remove(timerId)
    }

    @Synchronized
    fun clearAll() {
        records.clear()
    }

    /**
     * Advances timer states against monotonic clock and returns newly triggered alerts in this tick.
     */
    @Synchronized
    fun tick(overrideNowMs: Long? = null): Pair<List<KitchenTimerItem>, List<TimerAlertEvent>> {
        val now = overrideNowMs ?: clockMsProvider()
        val alerts = mutableListOf<TimerAlertEvent>()
        val snapshots = records.values.map { rec ->
            val pausedMs = rec.pausedRemainingMs
            if (pausedMs != null) {
                KitchenTimerItem(
                    id = rec.id,
                    label = rec.label,
                    totalDurationSeconds = rec.totalDurationSeconds,
                    remainingMillis = pausedMs,
                    status = TimerRiskStatus.PAUSED,
                    acknowledged = rec.acknowledged,
                    recipeId = rec.recipeId,
                    stepIndex = rec.stepIndex,
                    potZoneLabel = rec.potZoneLabel,
                )
            } else {
                val remMs = rec.targetEndRealtimeMs - now
                val status: TimerRiskStatus
                if (remMs > 0L) {
                    status = TimerRiskStatus.RUNNING
                } else {
                    if (!rec.initialCompletionFired) {
                        rec.initialCompletionFired = true
                        alerts.add(
                            TimerAlertEvent(
                                timerId = rec.id,
                                label = rec.label,
                                recipeId = rec.recipeId,
                                isOvertimeRepeat = false,
                                overtimeSeconds = 0,
                            ),
                        )
                    }
                    val overtimeMs = -remMs
                    if (overtimeMs < 1000L) {
                        status = TimerRiskStatus.COMPLETED
                    } else {
                        status = TimerRiskStatus.OVERTIME
                        if (!rec.acknowledged) {
                            val bucket = overtimeMs / OVERTIME_REPEAT_INTERVAL_MS
                            if (bucket > rec.lastRepeatAlertOvertimeBucket) {
                                rec.lastRepeatAlertOvertimeBucket = bucket
                                alerts.add(
                                    TimerAlertEvent(
                                        timerId = rec.id,
                                        label = rec.label,
                                        recipeId = rec.recipeId,
                                        isOvertimeRepeat = true,
                                        overtimeSeconds = (overtimeMs / 1000L).toInt(),
                                    ),
                                )
                            }
                        }
                    }
                }
                KitchenTimerItem(
                    id = rec.id,
                    label = rec.label,
                    totalDurationSeconds = rec.totalDurationSeconds,
                    remainingMillis = remMs,
                    status = status,
                    acknowledged = rec.acknowledged,
                    recipeId = rec.recipeId,
                    stepIndex = rec.stepIndex,
                    potZoneLabel = rec.potZoneLabel,
                )
            }
        }
        return snapshots to alerts
    }

    @Synchronized
    fun snapshot(): List<KitchenTimerItem> = tick().first

    private fun assignDefaultPotZone(index: Int): String = when (index % 3) {
        0 -> "左灶头"
        1 -> "右蒸炖区"
        else -> "备菜料理台"
    }
}
