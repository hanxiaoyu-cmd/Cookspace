package com.pico.cookassistant.domain

import com.pico.cookassistant.data.local.SampleRecipes
import org.junit.Assert.assertTrue
import org.junit.Test

class StepIngredientMatcherTest {

    @Test
    fun matchForStep_extractsRelevantDosagesForTomatoEggAndYuxiangPork() {
        val tomatoEgg = SampleRecipes.all.first { it.id == "bili_BV1MfpwzcEKA" }
        val step0Items = StepIngredientMatcher.matchForStep(tomatoEgg, tomatoEgg.steps[0])
        assertTrue(step0Items.any { it.name.contains("番茄") && it.amount.contains("320g") })
        assertTrue(step0Items.any { it.name.contains("鸡蛋") && it.amount.contains("3枚") })

        val yuxiangPork = SampleRecipes.all.first { it.id == "bili_BV1cs421M7AM" }
        val sauceStepItems = StepIngredientMatcher.matchForStep(yuxiangPork, yuxiangPork.steps[0])
        assertTrue(sauceStepItems.any { it.name.contains("陈醋") })
        assertTrue(sauceStepItems.any { it.name.contains("生抽") })
    }
}
