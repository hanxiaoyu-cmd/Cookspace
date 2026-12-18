package com.pico.cookassistant.ui

import com.pico.cookassistant.ui.components.AppOnboardingCatalog
import com.pico.cookassistant.ui.components.OnboardingVisualKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppOnboardingTest {

    @Test
    fun catalogCoversAllFourWholeAppStagesAndClampsBounds() {
        val pages = AppOnboardingCatalog.pages
        assertEquals(4, pages.size)
        assertEquals(
            listOf(
                OnboardingVisualKind.RECIPE_AND_AI,
                OnboardingVisualKind.PLANAR_WINGS,
                OnboardingVisualKind.MR_STAGE_WALL,
                OnboardingVisualKind.HAND_AND_WRIST,
            ),
            pages.map { it.visualKind },
        )
        assertTrue(pages.all { it.title.isNotBlank() && it.highlights.size == 3 })

        assertEquals(0, AppOnboardingCatalog.clampOrAdvancePage(0, -1))
        assertEquals(1, AppOnboardingCatalog.clampOrAdvancePage(0, +1))
        assertEquals(3, AppOnboardingCatalog.clampOrAdvancePage(3, +1))
        assertEquals(2, AppOnboardingCatalog.clampOrAdvancePage(3, -1))
    }
}
