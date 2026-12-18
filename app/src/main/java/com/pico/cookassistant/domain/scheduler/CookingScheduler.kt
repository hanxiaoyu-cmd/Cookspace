package com.pico.cookassistant.domain.scheduler

import com.pico.cookassistant.domain.model.CookingStep
import com.pico.cookassistant.domain.model.Recipe
import com.pico.cookassistant.domain.model.StepActivityType

data class ScheduledStepEntry(
    val recipeId: String,
    val recipeTitle: String,
    val stepIndex: Int,
    val step: CookingStep,
    val startSecond: Int,
    val endSecond: Int,
) {
    val durationSeconds: Int get() = endSecond - startSecond
}

data class ParallelSchedulePlan(
    val recipes: List<Recipe>,
    val dishStartOffsetsSeconds: Map<String, Int>,
    val timelineEntries: List<ScheduledStepEntry>,
    val sequentialTotalSeconds: Int,
    val parallelTotalSeconds: Int,
) {
    val savedSeconds: Int
        get() = (sequentialTotalSeconds - parallelTotalSeconds).coerceAtLeast(0)
}

object CookingScheduler {
    private const val SEARCH_GRANULARITY_SECONDS = 15

    fun estimateRemainingSeconds(recipe: Recipe, currentStepIndex: Int): Int {
        if (recipe.steps.isEmpty()) return 0
        val clamped = currentStepIndex.coerceIn(0, recipe.steps.lastIndex)
        return recipe.steps.drop(clamped).sumOf { it.durationSeconds.coerceAtLeast(0) }
    }

    /**
     * Schedules multiple dishes for a single home cook:
     * - ACTIVE steps (hands occupied) NEVER overlap in time across any dishes.
     * - PASSIVE steps (steaming, simmering, marinating) MAY overlap with other dishes' ACTIVE or PASSIVE steps.
     * - Anchors the longest dish at t=0 and searches backwards from its finish time in 15s increments
     *   for the latest conflict-free start offset so dishes finish hot together, falling back to greedy earliest slot.
     */
    fun buildSchedule(selectedRecipes: List<Recipe>): ParallelSchedulePlan {
        if (selectedRecipes.isEmpty()) {
            return ParallelSchedulePlan(
                recipes = emptyList(),
                dishStartOffsetsSeconds = emptyMap(),
                timelineEntries = emptyList(),
                sequentialTotalSeconds = 0,
                parallelTotalSeconds = 0,
            )
        }

        val sequentialTotal = selectedRecipes.sumOf { recipe ->
            recipe.steps.sumOf { it.durationSeconds.coerceAtLeast(10) }
        }

        // Sort dishes by total duration descending; longest dish anchors at offset 0
        val sorted = selectedRecipes.sortedByDescending { recipe ->
            recipe.steps.sumOf { it.durationSeconds.coerceAtLeast(10) }
        }

        val occupiedActiveIntervals = mutableListOf<IntRange>()
        val startOffsets = LinkedHashMap<String, Int>()
        val allEntries = mutableListOf<ScheduledStepEntry>()

        val anchorDish = sorted.first()
        val anchorDuration = placeDishAtOffset(
            recipe = anchorDish,
            offsetSeconds = 0,
            occupiedActiveIntervals = occupiedActiveIntervals,
            outEntries = allEntries,
        )
        startOffsets[anchorDish.id] = 0
        var currentHorizon = anchorDuration

        for (dish in sorted.drop(1)) {
            val dishDuration = dish.steps.sumOf { it.durationSeconds.coerceAtLeast(10) }
            val idealLatestStart = ((currentHorizon - dishDuration).coerceAtLeast(0) /
                SEARCH_GRANULARITY_SECONDS) * SEARCH_GRANULARITY_SECONDS

            var chosenOffset: Int? = null
            // 1. Reverse search from ideal latest start down to 0 so dishes finish near the same time
            var candidate = idealLatestStart
            while (candidate >= 0) {
                if (canPlaceDishWithoutActiveConflict(dish, candidate, occupiedActiveIntervals)) {
                    chosenOffset = candidate
                    break
                }
                candidate -= SEARCH_GRANULARITY_SECONDS
            }

            // 2. Fallback: greedy forward search for earliest conflict-free slot after idealLatestStart
            if (chosenOffset == null) {
                var forward = idealLatestStart + SEARCH_GRANULARITY_SECONDS
                val maxBound = sequentialTotal + SEARCH_GRANULARITY_SECONDS
                while (forward <= maxBound) {
                    if (canPlaceDishWithoutActiveConflict(dish, forward, occupiedActiveIntervals)) {
                        chosenOffset = forward
                        break
                    }
                    forward += SEARCH_GRANULARITY_SECONDS
                }
            }

            val finalOffset = chosenOffset ?: currentHorizon
            startOffsets[dish.id] = finalOffset
            val dishEnd = placeDishAtOffset(
                recipe = dish,
                offsetSeconds = finalOffset,
                occupiedActiveIntervals = occupiedActiveIntervals,
                outEntries = allEntries,
            )
            if (dishEnd > currentHorizon) {
                currentHorizon = dishEnd
            }
        }

        val sortedTimeline = allEntries.sortedWith(
            compareBy<ScheduledStepEntry> { it.startSecond }
                .thenBy { if (it.step.activityType == StepActivityType.ACTIVE) 0 else 1 }
                .thenBy { it.recipeTitle },
        )

        val parallelTotal = sortedTimeline.maxOfOrNull { it.endSecond } ?: 0
        return ParallelSchedulePlan(
            recipes = selectedRecipes,
            dishStartOffsetsSeconds = startOffsets,
            timelineEntries = sortedTimeline,
            sequentialTotalSeconds = sequentialTotal,
            parallelTotalSeconds = parallelTotal,
        )
    }

    private fun canPlaceDishWithoutActiveConflict(
        recipe: Recipe,
        offsetSeconds: Int,
        occupiedActive: List<IntRange>,
    ): Boolean {
        var cursor = offsetSeconds
        for (step in recipe.steps) {
            val dur = step.durationSeconds.coerceAtLeast(10)
            val start = cursor
            val end = cursor + dur
            if (step.activityType == StepActivityType.ACTIVE) {
                val hasOverlap = occupiedActive.any { existing ->
                    start < (existing.last + 1) && end > existing.first
                }
                if (hasOverlap) return false
            }
            cursor = end
        }
        return true
    }

    private fun placeDishAtOffset(
        recipe: Recipe,
        offsetSeconds: Int,
        occupiedActiveIntervals: MutableList<IntRange>,
        outEntries: MutableList<ScheduledStepEntry>,
    ): Int {
        var cursor = offsetSeconds
        recipe.steps.forEachIndexed { idx, step ->
            val dur = step.durationSeconds.coerceAtLeast(10)
            val start = cursor
            val end = cursor + dur
            if (step.activityType == StepActivityType.ACTIVE) {
                occupiedActiveIntervals.add(start until end)
            }
            outEntries.add(
                ScheduledStepEntry(
                    recipeId = recipe.id,
                    recipeTitle = recipe.title,
                    stepIndex = idx,
                    step = step,
                    startSecond = start,
                    endSecond = end,
                ),
            )
            cursor = end
        }
        return cursor
    }
}
