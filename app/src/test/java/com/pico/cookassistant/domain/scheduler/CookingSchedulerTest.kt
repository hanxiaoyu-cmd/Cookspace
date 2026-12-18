package com.pico.cookassistant.domain.scheduler

import com.pico.cookassistant.data.local.SampleRecipes
import com.pico.cookassistant.domain.model.StepActivityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CookingSchedulerTest {

    @Test
    fun estimateRemainingSeconds_calculatesRemainingStepsAccurately() {
        val tomatoEgg = SampleRecipes.all.first { it.id == "bili_BV1MfpwzcEKA" }
        // Steps: 120s, 60s, 120s, 60s => total 360s
        assertEquals(360, CookingScheduler.estimateRemainingSeconds(tomatoEgg, 0))
        assertEquals(180, CookingScheduler.estimateRemainingSeconds(tomatoEgg, 2))
        assertEquals(60, CookingScheduler.estimateRemainingSeconds(tomatoEgg, 3))
    }

    @Test
    fun buildSchedule_overlapsPassiveSimmeringWithActiveStirFryToSaveTime() {
        val tomatoEgg = SampleRecipes.all.first { it.id == "bili_BV1MfpwzcEKA" }
        val braisedPork = SampleRecipes.all.first { it.id == "bili_BV1zZ421M7Ez" }

        val plan = CookingScheduler.buildSchedule(listOf(tomatoEgg, braisedPork))

        assertTrue(
            "Parallel schedule (${plan.parallelTotalSeconds}s) should save time vs sequential (${plan.sequentialTotalSeconds}s)",
            plan.savedSeconds >= 240,
        )
        assertTrue(plan.parallelTotalSeconds < plan.sequentialTotalSeconds)
    }

    @Test
    fun buildSchedule_guaranteesZeroActiveStepOverlapAcrossAllFourDishes() {
        val plan = CookingScheduler.buildSchedule(SampleRecipes.all)
        val activeEntries = plan.timelineEntries
            .filter { it.step.activityType == StepActivityType.ACTIVE }
            .sortedBy { it.startSecond }

        assertTrue(activeEntries.size >= 10)
        for (i in 0 until activeEntries.lastIndex) {
            val current = activeEntries[i]
            val next = activeEntries[i + 1]
            assertTrue(
                "Active steps must never overlap: ${current.recipeTitle}[${current.startSecond}..${current.endSecond}] vs ${next.recipeTitle}[${next.startSecond}..${next.endSecond}]",
                current.endSecond <= next.startSecond,
            )
        }
    }
}
