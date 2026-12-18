package com.pico.cookassistant.domain

import com.pico.cookassistant.domain.model.ActionVisualTag
import com.pico.cookassistant.domain.model.CookingStep
import com.pico.cookassistant.domain.model.IngredientItem
import com.pico.cookassistant.domain.model.Recipe

/**
 * Pure-JVM contextual matcher that surfaces exact ingredient names & dosages
 * relevant to the active [CookingStep] directly inside the step card.
 */
object StepIngredientMatcher {
    private val STRIP_PREFIXES = listOf("熟透", "精品", "水发", "新鲜", "嫩", "老", "大", "小", "食用")

    fun matchForStep(recipe: Recipe, step: CookingStep): List<IngredientItem> {
        if (recipe.ingredients.isEmpty()) return emptyList()
        val stepText = "${step.title} ${step.instruction}"
        val wantsSauceOrMarinade = stepText.contains("碗汁") ||
            stepText.contains("料汁") ||
            stepText.contains("调汁") ||
            stepText.contains("上浆") ||
            stepText.contains("腌")

        val matched = recipe.ingredients.filter { item ->
            val tokens = extractSearchTokens(item.name)
            tokens.any { token -> stepText.contains(token) } ||
                (wantsSauceOrMarinade && item.category == "调料" && stepText.contains(item.name.take(2)))
        }

        if (matched.isNotEmpty()) {
            return matched.take(8)
        }
        if (step.index == 0 && step.actionVisualTag == ActionVisualTag.PREP) {
            return recipe.ingredients.filter { it.category == "主料" || it.category == "配料" }.take(6)
        }
        return emptyList()
    }

    private fun extractSearchTokens(rawName: String): List<String> {
        val parts = rawName
            .replace("（", " ")
            .replace("）", " ")
            .split("与", "和", "/", "、", " ")
            .map { it.trim() }
            .filter { it.length >= 2 }

        val out = LinkedHashSet<String>()
        if (rawName.length >= 2) out.add(rawName)
        for (part in parts) {
            out.add(part)
            var cleaned = part
            for (prefix in STRIP_PREFIXES) {
                if (cleaned.startsWith(prefix) && cleaned.length - prefix.length >= 2) {
                    cleaned = cleaned.removePrefix(prefix)
                    out.add(cleaned)
                }
            }
            if (cleaned.contains("葱") && cleaned.length <= 3) out.add("葱")
            if (cleaned.contains("姜") && cleaned.length <= 3) out.add("姜")
            if (cleaned.contains("蒜") && cleaned.length <= 3) out.add("蒜")
            if (cleaned.endsWith("油") && cleaned.length >= 3) out.add(cleaned)
            if (cleaned.endsWith("肉") && cleaned.length >= 3) {
                out.add(cleaned.removeSuffix("肉"))
            }
            if (cleaned.endsWith("丝") && cleaned.length >= 3) {
                out.add(cleaned.removeSuffix("丝"))
            }
        }
        return out.filter { it.length >= 2 || it in listOf("葱", "姜", "蒜", "盐", "糖", "醋") }
    }
}
