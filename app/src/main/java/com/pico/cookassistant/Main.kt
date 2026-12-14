package com.pico.cookassistant

import com.pico.cookassistant.content.HomePage
import com.pico.cookassistant.content.KITCHEN_MR_STAGE_ID
import com.pico.cookassistant.ui.mr.KitchenMRStage
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.platform.ability.UpperLimbRenderMode

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        // Shared Space 3D Frosted-Glass Multi-Window Container (TabBar + Main Pages + 14° Subwindow + Toolbar)
        DefaultWindowContainer {
            PicoTheme {
                HomePage()
            }
        }

        // Full-Space Mixed Reality Kitchen Stage (VST Color Passthrough + Real Upper-Limb Hand Occlusion)
        Stage(
            id = KITCHEN_MR_STAGE_ID,
            upperLimbRenderMode = UpperLimbRenderMode.Visible,
        ) {
            PicoTheme {
                KitchenMRStage()
            }
        }
    }
