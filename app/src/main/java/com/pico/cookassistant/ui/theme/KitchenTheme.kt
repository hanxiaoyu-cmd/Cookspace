package com.pico.cookassistant.ui.theme

import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Build
import android.view.View
import android.view.Window
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.pico.cookassistant.domain.model.ActionVisualTag
import com.pico.cookassistant.domain.model.Recipe
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.hover.spring
import com.pico.spatial.ui.foundation.layout.zOffset
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import com.pico.spatial.ui.platform.MaterialHighlight

object KitchenRadii {
    val Window: Dp = 28.dp
    val Panel: Dp = 26.dp
    val Card: Dp = 20.dp
    val Inner: Dp = 14.dp
    val Pill: Dp = 999.dp
}

/**
 * Dynamic Dish-Adaptive Spatial Palette.
 * Extracts a calm, restrained culinary hue from the dish photograph with semantic fallback.
 */
data class DishGlassPalette(
    val accent: Color,
    val textAccent: Color,
    val glow: Color,
    val rim: Color,
    val pillBg: Color,
    val ambientWash: Color,
) {
    @Composable
    fun adaptiveTextColor(): Color = if (isSystemInDarkTheme()) accent else textAccent
}

object DishThemeExtractor {
    // Reactive map so Compose screens animate smoothly as soon as a dish cover photo decodes!
    val extractedPalettes = mutableStateMapOf<String, DishGlassPalette>()

    fun fromHue(hueDeg: Float, saturation: Float = 0.38f): DishGlassPalette {
        val clampedH = ((hueDeg % 360f) + 360f) % 360f
        val clampedS = saturation.coerceIn(0.28f, 0.46f)
        val hsv = floatArrayOf(clampedH, clampedS, 0.90f)
        val argb = android.graphics.Color.HSVToColor(hsv)
        val r = android.graphics.Color.red(argb) / 255f
        val g = android.graphics.Color.green(argb) / 255f
        val b = android.graphics.Color.blue(argb) / 255f
        val accent = Color(r, g, b, 1f, ColorSpaces.DisplayP3)

        // Rich deeper jewel-ink tone for crisp text legibility on PICO OS 6 light frosted glass
        val textVal = if (clampedH in 38f..175f) 0.50f else 0.58f
        val textSat = (clampedS + 0.22f).coerceIn(0.56f, 0.80f)
        val textArgb = android.graphics.Color.HSVToColor(floatArrayOf(clampedH, textSat, textVal))
        val textAccent = Color(
            red = android.graphics.Color.red(textArgb) / 255f,
            green = android.graphics.Color.green(textArgb) / 255f,
            blue = android.graphics.Color.blue(textArgb) / 255f,
            alpha = 1f,
            colorSpace = ColorSpaces.DisplayP3,
        )
        return DishGlassPalette(
            accent = accent,
            textAccent = textAccent,
            glow = Color(r, g, b, 0.14f, ColorSpaces.DisplayP3),
            rim = Color(r, g, b, 0.42f, ColorSpaces.DisplayP3),
            pillBg = Color(r, g, b, 0.15f, ColorSpaces.DisplayP3),
            ambientWash = Color(r, g, b, 0.045f, ColorSpaces.DisplayP3),
        )
    }

    /**
     * Extracts the dominant culinary hue from the center 70% of a dish photograph,
     * ignoring neutral dark plates/counters and specular white glares.
     */
    fun extractAndCacheFromBitmap(cacheKey: String, bitmap: Bitmap) {
        if (cacheKey.isBlank() || extractedPalettes.containsKey(cacheKey)) return
        val w = bitmap.width
        val h = bitmap.height
        if (w < 8 || h < 8) return

        val startX = (w * 0.15f).toInt()
        val endX = (w * 0.85f).toInt()
        val startY = (h * 0.15f).toInt()
        val endY = (h * 0.85f).toInt()
        val stepX = ((endX - startX) / 24).coerceAtLeast(1)
        val stepY = ((endY - startY) / 24).coerceAtLeast(1)

        val binWeights = FloatArray(36)
        val binHueSums = FloatArray(36)
        val binSatSums = FloatArray(36)
        val hsv = FloatArray(3)

        var y = startY
        while (y < endY) {
            var x = startX
            while (x < endX) {
                val pixel = bitmap.getPixel(x, y)
                android.graphics.Color.colorToHSV(pixel, hsv)
                val hue = hsv[0]
                val sat = hsv[1]
                val value = hsv[2]
                if (sat >= 0.24f && value in 0.22f..0.95f) {
                    val bin = ((hue / 10f).toInt()).coerceIn(0, 35)
                    val weight = sat * sat * value
                    binWeights[bin] += weight
                    binHueSums[bin] += hue * weight
                    binSatSums[bin] += sat * weight
                }
                x += stepX
            }
            y += stepY
        }

        var bestBin = -1
        var bestWeight = 0f
        for (i in 0 until 36) {
            if (binWeights[i] > bestWeight) {
                bestWeight = binWeights[i]
                bestBin = i
            }
        }
        if (bestBin >= 0 && bestWeight > 0.5f) {
            val avgHue = binHueSums[bestBin] / bestWeight
            val avgSat = (binSatSums[bestBin] / bestWeight).coerceIn(0.28f, 0.46f)
            extractedPalettes[cacheKey] = fromHue(avgHue, avgSat)
        }
    }

    /**
     * Resolves the best available palette for [recipe]:
     * 1) Extracted restrained chromatic palette from the dish photograph if available.
     * 2) Instant semantic culinary hue based on dish name & ingredients.
     */
    fun paletteFor(recipe: Recipe?): DishGlassPalette {
        if (recipe == null) return defaultNeutralPalette()
        if (recipe.coverUrlOrPath.isNotBlank()) {
            extractedPalettes[recipe.coverUrlOrPath]?.let { return it }
        }
        val text = recipe.title + " " + recipe.ingredients.take(4).joinToString(" ") { it.name }
        return when {
            listOf("番茄", "西红柿", "麻辣", "水煮", "鱼香", "剁椒", "红油", "麻婆", "辣子", "宫保").any { text.contains(it) } ->
                fromHue(14f, 0.42f)
            listOf("可乐", "红烧", "卤", "酱", "照烧", "糖醋", "排骨", "牛肉", "牛腩", "焖").any { text.contains(it) } ->
                fromHue(28f, 0.40f)
            listOf("西兰花", "青菜", "菠菜", "青椒", "黄瓜", "毛豆", "蒜蓉", "葱油", "芹菜", "翠").any { text.contains(it) } ->
                fromHue(146f, 0.36f)
            listOf("清蒸", "鲈鱼", "白切", "海鲜", "清炖", "冬瓜", "豆腐", "鱼汤", "银耳").any { text.contains(it) } ->
                fromHue(196f, 0.34f)
            listOf("土豆", "鸡蛋", "滑蛋", "咖喱", "玉米", "金汤", "酸汤", "柠檬", "酸辣").any { text.contains(it) } ->
                fromHue(42f, 0.40f)
            listOf("茄子", "紫薯", "芋头", "蓝莓", "红酒").any { text.contains(it) } ->
                fromHue(286f, 0.34f)
            else -> fromHue(30f, 0.36f)
        }
    }

    fun defaultNeutralPalette(): DishGlassPalette = DishGlassPalette(
        accent = KitchenColors.ChampagneAccent,
        textAccent = KitchenColors.ChampagneText,
        glow = KitchenColors.ChampagneSoft,
        rim = KitchenColors.ChampagneBorder,
        pillBg = KitchenColors.ChampagneSoft,
        ambientWash = Color(230 / 255f, 165 / 255f, 108 / 255f, 0.04f, ColorSpaces.DisplayP3),
    )
}

/**
 * Architectural Culinary Glass palette (Display-P3) calibrated for PICO OS 6
 * native frosted-glass windows and bright real-kitchen MR passthrough.
 */
object KitchenColors {
    val InkDark = Color(
        red = 20 / 255f,
        green = 23 / 255f,
        blue = 31 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )

    val PearlPrimary = Color(
        red = 245 / 255f,
        green = 246 / 255f,
        blue = 248 / 255f,
        alpha = 242 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )

    val ChampagneAccent = Color(
        red = 230 / 255f,
        green = 165 / 255f,
        blue = 108 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val ChampagneText = Color(
        red = 154 / 255f,
        green = 82 / 255f,
        blue = 22 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val AmberText = Color(
        red = 154 / 255f,
        green = 95 / 255f,
        blue = 6 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val IceText = Color(
        red = 22 / 255f,
        green = 104 / 255f,
        blue = 178 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val RoseText = Color(
        red = 184 / 255f,
        green = 34 / 255f,
        blue = 48 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val ChampagneSoft = Color(
        red = 230 / 255f,
        green = 165 / 255f,
        blue = 108 / 255f,
        alpha = 34 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val ChampagneBorder = Color(
        red = 235 / 255f,
        green = 182 / 255f,
        blue = 132 / 255f,
        alpha = 112 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )

    // Clean translucent planar surface tokens (no nested hardware blur)
    val PlanarDarkStandard = Color(1f, 1f, 1f, 0.065f, ColorSpaces.DisplayP3)
    val PlanarDarkElevated = Color(1f, 1f, 1f, 0.115f, ColorSpaces.DisplayP3)
    val PlanarDarkRecessed = Color(12 / 255f, 15 / 255f, 22 / 255f, 0.24f, ColorSpaces.DisplayP3)
    val PlanarDarkBorder = Color(1f, 1f, 1f, 0.14f, ColorSpaces.DisplayP3)

    val PlanarLightStandard = Color(1f, 1f, 1f, 0.44f, ColorSpaces.DisplayP3)
    val PlanarLightElevated = Color(1f, 1f, 1f, 0.64f, ColorSpaces.DisplayP3)
    val PlanarLightRecessed = Color(18 / 255f, 24 / 255f, 36 / 255f, 0.06f, ColorSpaces.DisplayP3)
    val PlanarLightBorder = Color(18 / 255f, 24 / 255f, 36 / 255f, 0.10f, ColorSpaces.DisplayP3)

    // MR VST Optical Scrim tokens (high legibility against bright sunlit kitchens)
    val MrPanelScrimTop = Color(18 / 255f, 22 / 255f, 30 / 255f, 0.84f, ColorSpaces.DisplayP3)
    val MrPanelScrimBottom = Color(13 / 255f, 16 / 255f, 23 / 255f, 0.78f, ColorSpaces.DisplayP3)
    val MrPillScrim = Color(10 / 255f, 13 / 255f, 19 / 255f, 0.88f, ColorSpaces.DisplayP3)
    val MrRimHighlight = Color(1f, 1f, 1f, 0.22f, ColorSpaces.DisplayP3)
    val MrTextPrimary = Color(246 / 255f, 247 / 255f, 250 / 255f, 1f, ColorSpaces.DisplayP3)
    val MrTextSecondary = Color(204 / 255f, 210 / 255f, 220 / 255f, 1f, ColorSpaces.DisplayP3)

    val GlassFrostTop = Color(1f, 1f, 1f, 0.10f, ColorSpaces.DisplayP3)
    val GlassFrostMid = Color(1f, 1f, 1f, 0.04f, ColorSpaces.DisplayP3)
    val GlassFrostBottom = Color(1f, 1f, 1f, 0.02f, ColorSpaces.DisplayP3)

    val GlassElevatedTop = Color(1f, 1f, 1f, 0.14f, ColorSpaces.DisplayP3)
    val GlassElevatedBottom = Color(1f, 1f, 1f, 0.05f, ColorSpaces.DisplayP3)

    val GlassWell = Color(10 / 255f, 14 / 255f, 22 / 255f, 0.22f, ColorSpaces.DisplayP3)
    val GlassControlFill = Color(1f, 1f, 1f, 0.12f, ColorSpaces.DisplayP3)
    val GlassControlSubtle = Color(1f, 1f, 1f, 0.07f, ColorSpaces.DisplayP3)

    // Subtle neutral Fresnel rim tokens
    val SpecularHighlight = Color(1f, 1f, 1f, 0.34f, ColorSpaces.DisplayP3)
    val SpecularMid = Color(1f, 1f, 1f, 0.12f, ColorSpaces.DisplayP3)
    val SpecularBounce = Color(1f, 1f, 1f, 0.20f, ColorSpaces.DisplayP3)
    val PrismCyan = Color(154 / 255f, 214 / 255f, 244 / 255f, 0.22f, ColorSpaces.DisplayP3)
    val PrismWarm = Color(242 / 255f, 212 / 255f, 178 / 255f, 0.20f, ColorSpaces.DisplayP3)

    val SageCrystal = Color(
        red = 25 / 255f,
        green = 122 / 255f,
        blue = 80 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val SageBright = Color(
        red = 104 / 255f,
        green = 211 / 255f,
        blue = 160 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val SageGlow = Color(30 / 255f, 166 / 255f, 112 / 255f, 0.14f, ColorSpaces.DisplayP3)

    @Composable
    fun adaptiveSage(): Color = if (isSystemInDarkTheme()) SageBright else SageCrystal

    @Composable
    fun adaptiveChampagne(): Color = if (isSystemInDarkTheme()) ChampagneAccent else ChampagneText

    @Composable
    fun adaptiveAmber(): Color = if (isSystemInDarkTheme()) HoneyAmber else AmberText

    @Composable
    fun adaptiveIce(): Color = if (isSystemInDarkTheme()) IceMist else IceText

    @Composable
    fun adaptiveRose(): Color = if (isSystemInDarkTheme()) RoseAlert else RoseText

    val HoneyAmber = Color(
        red = 240 / 255f,
        green = 189 / 255f,
        blue = 89 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )

    val RoseAlert = Color(
        red = 242 / 255f,
        green = 107 / 255f,
        blue = 118 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val RoseGlow = Color(242 / 255f, 107 / 255f, 118 / 255f, 0.16f, ColorSpaces.DisplayP3)

    val IceMist = Color(
        red = 136 / 255f,
        green = 200 / 255f,
        blue = 247 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val IceGlow = Color(136 / 255f, 200 / 255f, 247 / 255f, 0.13f, ColorSpaces.DisplayP3)

    fun visualTagPalette(tag: ActionVisualTag): Pair<Color, Color> = when (tag) {
        ActionVisualTag.PREP -> IceMist to Color(102 / 255f, 184 / 255f, 255 / 255f, 0.14f, ColorSpaces.DisplayP3)
        ActionVisualTag.BOIL -> Color(104 / 255f, 214 / 255f, 210 / 255f, 1f, ColorSpaces.DisplayP3) to
            Color(104 / 255f, 214 / 255f, 210 / 255f, 0.14f, ColorSpaces.DisplayP3)
        ActionVisualTag.STEAM -> Color(158 / 255f, 210 / 255f, 248 / 255f, 1f, ColorSpaces.DisplayP3) to
            Color(158 / 255f, 210 / 255f, 248 / 255f, 0.14f, ColorSpaces.DisplayP3)
        ActionVisualTag.SIMMER -> HoneyAmber to Color(240 / 255f, 189 / 255f, 89 / 255f, 0.14f, ColorSpaces.DisplayP3)
        ActionVisualTag.SAUCE -> ChampagneAccent to Color(230 / 255f, 165 / 255f, 108 / 255f, 0.14f, ColorSpaces.DisplayP3)
        ActionVisualTag.PLATE -> SageBright to Color(104 / 255f, 211 / 255f, 160 / 255f, 0.14f, ColorSpaces.DisplayP3)
        ActionVisualTag.FRY -> RoseAlert to Color(242 / 255f, 107 / 255f, 118 / 255f, 0.14f, ColorSpaces.DisplayP3)
    }

    fun dishAuraColor(seed: String): Color {
        val palette = listOf(
            Color(230 / 255f, 165 / 255f, 108 / 255f, 0.16f, ColorSpaces.DisplayP3),
            Color(136 / 255f, 200 / 255f, 247 / 255f, 0.16f, ColorSpaces.DisplayP3),
            Color(104 / 255f, 211 / 255f, 160 / 255f, 0.16f, ColorSpaces.DisplayP3),
            Color(198 / 255f, 168 / 255f, 238 / 255f, 0.16f, ColorSpaces.DisplayP3),
        )
        return palette[(seed.hashCode() and 0x7FFFFFFF) % palette.size]
    }
}

enum class GlassSurfaceTone {
    STANDARD,
    ELEVATED,
    RECESSED,
    ACCENT_WARM,
    ACCENT_SAGE,
    ACCENT_ROSE,
    ACCENT_ICE,
}

/**
 * Clean Spatial Surface modifier for Planar Windows, Subwindows, and Sheets:
 * - Restores native PICO OS 6 hardware frosted glass (`Material.Thin` + `MaterialHighlight.Visible`)
 *   for non-recessed containers, with subtle top tint/glow and a crisp Fresnel specular rim.
 * - Keeps Z-offset subtle and omits diagonal rainbow streaks.
 */
@Composable
fun Modifier.liquidGlassSurface(
    elevationZ: Float = 0f,
    cornerRadius: Dp = KitchenRadii.Card,
    tone: GlassSurfaceTone = GlassSurfaceTone.STANDARD,
    interactiveHover: Boolean = false,
    hoverScale: Float = 1.008f,
    customAccent: Color? = null,
): Modifier {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(cornerRadius)

    val fillBrush = when (tone) {
        GlassSurfaceTone.RECESSED -> Brush.verticalGradient(
            listOf(
                if (dark) KitchenColors.GlassWell else Color(18 / 255f, 24 / 255f, 36 / 255f, 0.06f, ColorSpaces.DisplayP3),
                if (dark) Color(10 / 255f, 14 / 255f, 22 / 255f, 0.12f, ColorSpaces.DisplayP3) else Color(18 / 255f, 24 / 255f, 36 / 255f, 0.03f, ColorSpaces.DisplayP3),
            ),
        )
        GlassSurfaceTone.ACCENT_WARM -> Brush.verticalGradient(
            listOf(
                KitchenColors.ChampagneAccent.copy(alpha = 0.16f),
                KitchenColors.GlassFrostBottom,
            ),
        )
        GlassSurfaceTone.ACCENT_SAGE -> Brush.verticalGradient(
            listOf(
                KitchenColors.SageBright.copy(alpha = 0.15f),
                KitchenColors.GlassFrostBottom,
            ),
        )
        GlassSurfaceTone.ACCENT_ROSE -> Brush.verticalGradient(
            listOf(
                KitchenColors.RoseAlert.copy(alpha = 0.19f),
                KitchenColors.GlassFrostBottom,
            ),
        )
        GlassSurfaceTone.ACCENT_ICE -> Brush.verticalGradient(
            listOf(
                KitchenColors.IceMist.copy(alpha = 0.15f),
                KitchenColors.GlassFrostBottom,
            ),
        )
        GlassSurfaceTone.ELEVATED -> {
            if (customAccent != null) {
                Brush.verticalGradient(
                    listOf(
                        customAccent.copy(alpha = 0.12f),
                        KitchenColors.GlassElevatedTop,
                        KitchenColors.GlassElevatedBottom,
                    ),
                )
            } else {
                Brush.verticalGradient(listOf(KitchenColors.GlassElevatedTop, KitchenColors.GlassElevatedBottom))
            }
        }
        GlassSurfaceTone.STANDARD -> {
            if (customAccent != null) {
                Brush.verticalGradient(
                    listOf(
                        customAccent.copy(alpha = 0.08f),
                        KitchenColors.GlassFrostMid,
                        KitchenColors.GlassFrostBottom,
                    ),
                )
            } else {
                Brush.verticalGradient(listOf(KitchenColors.GlassFrostTop, KitchenColors.GlassFrostBottom))
            }
        }
    }

    val borderBrush = when {
        customAccent != null -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.72f),
                customAccent.copy(alpha = 0.56f),
                Color.White.copy(alpha = 0.34f),
            ),
        )
        tone == GlassSurfaceTone.RECESSED -> Brush.linearGradient(
            listOf(
                if (dark) Color(1f, 1f, 1f, 0.14f) else Color(18 / 255f, 24 / 255f, 36 / 255f, 0.10f),
                if (dark) Color(1f, 1f, 1f, 0.06f) else Color(18 / 255f, 24 / 255f, 36 / 255f, 0.05f),
            ),
        )
        tone == GlassSurfaceTone.ACCENT_ROSE -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.70f),
                KitchenColors.RoseAlert.copy(alpha = 0.58f),
                KitchenColors.RoseAlert.copy(alpha = 0.24f),
            ),
        )
        tone == GlassSurfaceTone.ACCENT_WARM -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.70f),
                KitchenColors.HoneyAmber.copy(alpha = 0.50f),
                Color.White.copy(alpha = 0.26f),
            ),
        )
        tone == GlassSurfaceTone.ACCENT_SAGE -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.70f),
                KitchenColors.SageBright.copy(alpha = 0.48f),
                Color.White.copy(alpha = 0.26f),
            ),
        )
        else -> Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.56f else 0.72f),
                if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.32f),
            ),
        )
    }

    val subtleStereoZ = when {
        tone == GlassSurfaceTone.RECESSED -> 0f
        elevationZ >= 14f -> (elevationZ * 0.65f).coerceIn(6f, 14f)
        else -> 0f
    }

    val useHardwareGlass = tone != GlassSurfaceTone.RECESSED
    val withMaterial = if (useHardwareGlass) {
        this
            .then(if (subtleStereoZ > 0f) Modifier.zOffset { subtleStereoZ } else Modifier)
            .clip(shape)
            .backgroundMaterial(
                enable = true,
                style = Material.Thin,
                highlight = MaterialHighlight.Visible,
            )
    } else {
        this
            .then(if (subtleStereoZ > 0f) Modifier.zOffset { subtleStereoZ } else Modifier)
            .clip(shape)
    }

    val topGlowColor = customAccent ?: Color.White
    val topGlowAlpha = when {
        customAccent != null -> 0.10f
        tone == GlassSurfaceTone.RECESSED -> 0f
        tone == GlassSurfaceTone.ELEVATED -> 0.09f
        else -> 0.06f
    }

    val base = withMaterial
        .background(fillBrush, shape)
        .then(
            if (topGlowAlpha > 0f) {
                Modifier.drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                topGlowColor.copy(alpha = topGlowAlpha),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.16f, -size.height * 0.04f),
                            radius = (size.width * 0.65f).coerceAtLeast(120f),
                        ),
                    )
                }
            } else {
                Modifier
            },
        )
        .border(width = 1.dp, brush = borderBrush, shape = shape)

    return if (interactiveHover) {
        base
            .spatialHoverEffect()
            .spatialHoverEffect { ctx ->
                animation(spring(dampingRatio = 0.86f, stiffness = 1280f, delayMillis = 0)) {
                    scale(if (ctx.isActive) hoverScale else 1f, origin = TransformOrigin.Center)
                }
            }
    } else {
        base
    }
}

/**
 * Clean translucent glass overlay for Full-Space MR (`StageStyle.Mixed`) panels.
 * Harmonizes with PICO OS 6 native `Material.Regular` without opaque dark scrims or glare streaks.
 */
fun Modifier.mrReadablePanelSurface(
    cornerRadius: Dp = KitchenRadii.Panel,
    accentRim: Color? = null,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.72f),
            (accentRim ?: KitchenColors.PrismCyan).copy(alpha = 0.50f),
            Color.White.copy(alpha = 0.34f),
        ),
    )
    return this
        .clip(shape)
        .drawBehind {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (accentRim ?: Color.White).copy(alpha = 0.12f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.16f, -size.height * 0.04f),
                    radius = (size.width * 0.72f).coerceAtLeast(140f),
                ),
            )
        }
        .border(1.dp, rimBrush, shape)
}

/**
 * Theme-adaptive subtle pill container for MR dosage tags, countertop timer capsules, and feedback HUDs.
 */
@Composable
fun Modifier.mrReadablePill(
    cornerRadius: Dp = KitchenRadii.Pill,
    accentRim: Color? = null,
): Modifier {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(cornerRadius)
    val fillColor = if (dark) Color(1f, 1f, 1f, 0.10f) else Color(18 / 255f, 24 / 255f, 36 / 255f, 0.065f)
    val borderColor = accentRim?.copy(alpha = 0.45f)
        ?: if (dark) Color.White.copy(alpha = 0.24f) else Color(18 / 255f, 24 / 255f, 36 / 255f, 0.14f)
    return this
        .clip(shape)
        .background(fillColor, shape)
        .border(1.dp, borderColor, shape)
}

/**
 * Backward-compatible alias that delegates to [mrReadablePanelSurface] without diagonal glare streaks.
 */
fun Modifier.mrGlassSpecularOverlay(
    cornerRadius: Dp = KitchenRadii.Panel,
    accentRim: Color? = null,
): Modifier = mrReadablePanelSurface(cornerRadius = cornerRadius, accentRim = accentRim)

@Composable
fun EnableWideGamutWindow() {
    val view = LocalView.current
    DisposableEffect(view) {
        var current: View? = view
        var target: Window? = null
        while (current != null) {
            if (current is DialogWindowProvider) {
                target = current.window
                break
            }
            current = current.parent as? View
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            target?.colorMode = ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT
        }
        onDispose { }
    }
}

object KitchenIcons {
    private class CrispVectorPainter(
        private val onDrawIcon: DrawScope.() -> Unit,
    ) : Painter() {
        override val intrinsicSize: Size = Size(48f, 48f)
        override fun DrawScope.onDraw() = onDrawIcon()
    }

    private fun DrawScope.strokeStyle(factor: Float = 0.082f) = Stroke(
        width = size.minDimension * factor,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )

    val RecipeBook: Painter = CrispVectorPainter {
        val st = strokeStyle()
        val r = size.minDimension * 0.14f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.18f, size.height * 0.14f),
            size = Size(size.width * 0.64f, size.height * 0.72f),
            cornerRadius = CornerRadius(r, r),
            style = st,
        )
        drawLine(Color.White, Offset(size.width * 0.34f, size.height * 0.37f), Offset(size.width * 0.66f, size.height * 0.37f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.34f, size.height * 0.55f), Offset(size.width * 0.58f, size.height * 0.55f), st.width, StrokeCap.Round)
    }

    val Checklist: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.082f
        drawLine(Color.White, Offset(size.width * 0.18f, size.height * 0.33f), Offset(size.width * 0.27f, size.height * 0.42f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.27f, size.height * 0.42f), Offset(size.width * 0.41f, size.height * 0.25f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.52f, size.height * 0.34f), Offset(size.width * 0.82f, size.height * 0.34f), sw, StrokeCap.Round)

        drawLine(Color.White, Offset(size.width * 0.18f, size.height * 0.66f), Offset(size.width * 0.27f, size.height * 0.75f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.27f, size.height * 0.75f), Offset(size.width * 0.41f, size.height * 0.58f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.52f, size.height * 0.67f), Offset(size.width * 0.82f, size.height * 0.67f), sw, StrokeCap.Round)
    }

    val ChefPot: Painter = CrispVectorPainter {
        val st = strokeStyle()
        val r = size.minDimension * 0.16f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.20f, size.height * 0.40f),
            size = Size(size.width * 0.60f, size.height * 0.42f),
            cornerRadius = CornerRadius(r, r),
            style = st,
        )
        drawLine(Color.White, Offset(size.width * 0.14f, size.height * 0.40f), Offset(size.width * 0.86f, size.height * 0.40f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.42f, size.height * 0.24f), Offset(size.width * 0.58f, size.height * 0.24f), st.width, StrokeCap.Round)
    }

    val TimerClock: Painter = CrispVectorPainter {
        val st = strokeStyle()
        drawCircle(
            color = Color.White,
            radius = size.minDimension * 0.34f,
            center = Offset(center.x, center.y + size.height * 0.04f),
            style = st,
        )
        drawLine(Color.White, Offset(size.width * 0.42f, size.height * 0.14f), Offset(size.width * 0.58f, size.height * 0.14f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(center.x, center.y + size.height * 0.04f), Offset(center.x, size.height * 0.34f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(center.x, center.y + size.height * 0.04f), Offset(size.width * 0.65f, center.y + size.height * 0.04f), st.width, StrokeCap.Round)
    }

    val SettingsGear: Painter = CrispVectorPainter {
        val st = strokeStyle()
        drawCircle(Color.White, radius = size.minDimension * 0.18f, center = center, style = st)
        drawCircle(Color.White, radius = size.minDimension * 0.35f, center = center, style = strokeStyle(0.065f))
    }

    val CloseCross: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.09f
        drawLine(Color.White, Offset(size.width * 0.25f, size.height * 0.25f), Offset(size.width * 0.75f, size.height * 0.75f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.75f, size.height * 0.25f), Offset(size.width * 0.25f, size.height * 0.75f), sw, StrokeCap.Round)
    }

    val SoundWave: Painter = CrispVectorPainter {
        val st = strokeStyle()
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.16f, size.height * 0.36f),
            size = Size(size.width * 0.22f, size.height * 0.28f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawArc(
            color = Color.White,
            startAngle = -45f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(size.width * 0.28f, size.height * 0.24f),
            size = Size(size.width * 0.50f, size.height * 0.52f),
            style = st,
        )
    }

    val SparkleAi: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.082f
        drawLine(Color.White, Offset(center.x, size.height * 0.14f), Offset(center.x, size.height * 0.86f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.14f, center.y), Offset(size.width * 0.86f, center.y), sw, StrokeCap.Round)
        drawCircle(Color.White, radius = size.minDimension * 0.12f, center = center)
    }

    val SpatialCube: Painter = CrispVectorPainter {
        val st = strokeStyle()
        val r = size.minDimension * 0.16f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.18f, size.height * 0.18f),
            size = Size(size.width * 0.64f, size.height * 0.64f),
            cornerRadius = CornerRadius(r, r),
            style = st,
        )
        drawCircle(Color.White, radius = size.minDimension * 0.10f, center = center)
    }

    val TrashBin: Painter = CrispVectorPainter {
        val st = strokeStyle()
        drawLine(Color.White, Offset(size.width * 0.20f, size.height * 0.28f), Offset(size.width * 0.80f, size.height * 0.28f), st.width, StrokeCap.Round)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.27f, size.height * 0.28f),
            size = Size(size.width * 0.46f, size.height * 0.54f),
            cornerRadius = CornerRadius(6f, 6f),
            style = st,
        )
        drawLine(Color.White, Offset(size.width * 0.40f, size.height * 0.18f), Offset(size.width * 0.60f, size.height * 0.18f), st.width, StrokeCap.Round)
    }

    val CheckMark: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.11f
        drawLine(Color.White, Offset(size.width * 0.20f, size.height * 0.52f), Offset(size.width * 0.42f, size.height * 0.74f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.42f, size.height * 0.74f), Offset(size.width * 0.80f, size.height * 0.28f), sw, StrokeCap.Round)
    }

    val ChevronLeft: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.095f
        drawLine(Color.White, Offset(size.width * 0.62f, size.height * 0.22f), Offset(size.width * 0.34f, size.height * 0.50f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.34f, size.height * 0.50f), Offset(size.width * 0.62f, size.height * 0.78f), sw, StrokeCap.Round)
    }

    val ChevronRight: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.095f
        drawLine(Color.White, Offset(size.width * 0.38f, size.height * 0.22f), Offset(size.width * 0.66f, size.height * 0.50f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.66f, size.height * 0.50f), Offset(size.width * 0.38f, size.height * 0.78f), sw, StrokeCap.Round)
    }

    val MenuList: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.088f
        drawLine(Color.White, Offset(size.width * 0.20f, size.height * 0.28f), Offset(size.width * 0.80f, size.height * 0.28f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.20f, size.height * 0.50f), Offset(size.width * 0.80f, size.height * 0.50f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.20f, size.height * 0.72f), Offset(size.width * 0.64f, size.height * 0.72f), sw, StrokeCap.Round)
    }

    val Flame: Painter = CrispVectorPainter {
        val st = strokeStyle(0.084f)
        val p = Path().apply {
            moveTo(size.width * 0.50f, size.height * 0.14f)
            cubicTo(
                size.width * 0.74f, size.height * 0.34f,
                size.width * 0.80f, size.height * 0.60f,
                size.width * 0.68f, size.height * 0.76f,
            )
            cubicTo(
                size.width * 0.58f, size.height * 0.88f,
                size.width * 0.36f, size.height * 0.88f,
                size.width * 0.28f, size.height * 0.72f,
            )
            cubicTo(
                size.width * 0.20f, size.height * 0.56f,
                size.width * 0.34f, size.height * 0.36f,
                size.width * 0.50f, size.height * 0.14f,
            )
            close()
        }
        drawPath(p, Color.White, style = st)
        drawCircle(Color.White, radius = size.minDimension * 0.08f, center = Offset(size.width * 0.50f, size.height * 0.65f))
    }

    val PlayTriangle: Painter = CrispVectorPainter {
        val p = Path().apply {
            moveTo(size.width * 0.32f, size.height * 0.22f)
            lineTo(size.width * 0.78f, size.height * 0.50f)
            lineTo(size.width * 0.32f, size.height * 0.78f)
            close()
        }
        drawPath(p, Color.White)
    }

    val PauseBars: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.13f
        drawLine(Color.White, Offset(size.width * 0.36f, size.height * 0.24f), Offset(size.width * 0.36f, size.height * 0.76f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.64f, size.height * 0.24f), Offset(size.width * 0.64f, size.height * 0.76f), sw, StrokeCap.Round)
    }

    val LoopArrows: Painter = CrispVectorPainter {
        val st = strokeStyle(0.085f)
        drawArc(
            color = Color.White,
            startAngle = -150f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = Offset(size.width * 0.18f, size.height * 0.18f),
            size = Size(size.width * 0.64f, size.height * 0.64f),
            style = st,
        )
        drawLine(Color.White, Offset(size.width * 0.64f, size.height * 0.20f), Offset(size.width * 0.78f, size.height * 0.24f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.74f, size.height * 0.38f), Offset(size.width * 0.78f, size.height * 0.24f), st.width, StrokeCap.Round)
    }

    val SpeedGauge: Painter = CrispVectorPainter {
        val st = strokeStyle(0.085f)
        drawArc(
            color = Color.White,
            startAngle = 150f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(size.width * 0.16f, size.height * 0.20f),
            size = Size(size.width * 0.68f, size.height * 0.68f),
            style = st,
        )
        drawLine(Color.White, Offset(center.x, size.height * 0.58f), Offset(size.width * 0.68f, size.height * 0.36f), st.width, StrokeCap.Round)
        drawCircle(Color.White, radius = size.minDimension * 0.07f, center = Offset(center.x, size.height * 0.58f))
    }

    val IngredientBowl: Painter = CrispVectorPainter {
        val st = strokeStyle(0.084f)
        drawLine(Color.White, Offset(size.width * 0.14f, size.height * 0.48f), Offset(size.width * 0.86f, size.height * 0.48f), st.width, StrokeCap.Round)
        drawArc(
            color = Color.White,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(size.width * 0.16f, size.height * 0.18f),
            size = Size(size.width * 0.68f, size.height * 0.60f),
            style = st,
        )
        drawLine(Color.White, Offset(size.width * 0.34f, size.height * 0.84f), Offset(size.width * 0.66f, size.height * 0.84f), st.width, StrokeCap.Round)
        drawCircle(Color.White, radius = size.minDimension * 0.085f, center = Offset(size.width * 0.38f, size.height * 0.34f))
        drawCircle(Color.White, radius = size.minDimension * 0.075f, center = Offset(size.width * 0.60f, size.height * 0.32f))
    }

    val LockClosed: Painter = CrispVectorPainter {
        val st = strokeStyle(0.085f)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.22f, size.height * 0.44f),
            size = Size(size.width * 0.56f, size.height * 0.40f),
            cornerRadius = CornerRadius(size.minDimension * 0.10f, size.minDimension * 0.10f),
            style = st,
        )
        drawArc(
            color = Color.White,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(size.width * 0.32f, size.height * 0.18f),
            size = Size(size.width * 0.36f, size.height * 0.46f),
            style = st,
        )
    }

    val LockOpen: Painter = CrispVectorPainter {
        val st = strokeStyle(0.085f)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.22f, size.height * 0.46f),
            size = Size(size.width * 0.56f, size.height * 0.38f),
            cornerRadius = CornerRadius(size.minDimension * 0.10f, size.minDimension * 0.10f),
            style = st,
        )
        drawArc(
            color = Color.White,
            startAngle = 195f,
            sweepAngle = 145f,
            useCenter = false,
            topLeft = Offset(size.width * 0.32f, size.height * 0.16f),
            size = Size(size.width * 0.36f, size.height * 0.46f),
            style = st,
        )
    }

    val VideoWindow: Painter = CrispVectorPainter {
        val st = strokeStyle(0.084f)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.14f, size.height * 0.24f),
            size = Size(size.width * 0.72f, size.height * 0.52f),
            cornerRadius = CornerRadius(size.minDimension * 0.12f, size.minDimension * 0.12f),
            style = st,
        )
        val tri = Path().apply {
            moveTo(size.width * 0.43f, size.height * 0.39f)
            lineTo(size.width * 0.62f, size.height * 0.50f)
            lineTo(size.width * 0.43f, size.height * 0.61f)
            close()
        }
        drawPath(tri, Color.White)
    }

    val ResetCenter: Painter = CrispVectorPainter {
        val st = strokeStyle(0.084f)
        drawCircle(Color.White, radius = size.minDimension * 0.26f, center = center, style = st)
        drawCircle(Color.White, radius = size.minDimension * 0.08f, center = center)
        drawLine(Color.White, Offset(center.x, size.height * 0.12f), Offset(center.x, size.height * 0.24f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(center.x, size.height * 0.76f), Offset(center.x, size.height * 0.88f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.12f, center.y), Offset(size.width * 0.24f, center.y), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.76f, center.y), Offset(size.width * 0.88f, center.y), st.width, StrokeCap.Round)
    }

    val HomeExit: Painter = CrispVectorPainter {
        val st = strokeStyle(0.085f)
        val roof = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.48f)
            lineTo(size.width * 0.50f, size.height * 0.18f)
            lineTo(size.width * 0.84f, size.height * 0.48f)
        }
        drawPath(roof, Color.White, style = st)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.26f, size.height * 0.46f),
            size = Size(size.width * 0.48f, size.height * 0.36f),
            cornerRadius = CornerRadius(size.minDimension * 0.08f, size.minDimension * 0.08f),
            style = st,
        )
    }

    val AlarmClock: Painter = CrispVectorPainter {
        val st = strokeStyle(0.082f)
        val dialCenter = Offset(center.x, size.height * 0.55f)
        drawCircle(
            color = Color.White,
            radius = size.minDimension * 0.33f,
            center = dialCenter,
            style = st,
        )
        // Balanced curved twin-bell arcs sitting cleanly on top shoulders of the dial
        drawArc(
            color = Color.White,
            startAngle = 195f,
            sweepAngle = 78f,
            useCenter = false,
            topLeft = Offset(size.width * 0.13f, size.height * 0.14f),
            size = Size(size.width * 0.26f, size.height * 0.24f),
            style = st,
        )
        drawArc(
            color = Color.White,
            startAngle = -93f,
            sweepAngle = 78f,
            useCenter = false,
            topLeft = Offset(size.width * 0.61f, size.height * 0.14f),
            size = Size(size.width * 0.26f, size.height * 0.24f),
            style = st,
        )
        // Crisp 12-and-3 hands
        drawLine(Color.White, dialCenter, Offset(center.x, size.height * 0.37f), st.width, StrokeCap.Round)
        drawLine(Color.White, dialCenter, Offset(size.width * 0.65f, dialCenter.y), st.width, StrokeCap.Round)
    }

    val StoveBurner: Painter = CrispVectorPainter {
        val st = strokeStyle(0.084f)
        drawCircle(Color.White, radius = size.minDimension * 0.34f, center = center, style = st)
        drawCircle(Color.White, radius = size.minDimension * 0.14f, center = center, style = st)
        drawLine(Color.White, Offset(center.x, size.height * 0.10f), Offset(center.x, size.height * 0.26f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(center.x, size.height * 0.74f), Offset(center.x, size.height * 0.90f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.10f, center.y), Offset(size.width * 0.26f, center.y), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.74f, center.y), Offset(size.width * 0.90f, center.y), st.width, StrokeCap.Round)
    }

    val LeafVeggie: Painter = CrispVectorPainter {
        val st = strokeStyle(0.084f)
        val p = Path().apply {
            moveTo(size.width * 0.22f, size.height * 0.78f)
            cubicTo(
                size.width * 0.20f, size.height * 0.32f,
                size.width * 0.54f, size.height * 0.16f,
                size.width * 0.80f, size.height * 0.20f,
            )
            cubicTo(
                size.width * 0.82f, size.height * 0.54f,
                size.width * 0.62f, size.height * 0.80f,
                size.width * 0.22f, size.height * 0.78f,
            )
            close()
        }
        drawPath(p, Color.White, style = st)
        drawLine(Color.White, Offset(size.width * 0.24f, size.height * 0.76f), Offset(size.width * 0.62f, size.height * 0.38f), st.width, StrokeCap.Round)
    }

    val SeasoningBottle: Painter = CrispVectorPainter {
        val st = strokeStyle(0.084f)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.28f, size.height * 0.36f),
            size = Size(size.width * 0.44f, size.height * 0.48f),
            cornerRadius = CornerRadius(size.minDimension * 0.12f, size.minDimension * 0.12f),
            style = st,
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.36f, size.height * 0.18f),
            size = Size(size.width * 0.28f, size.height * 0.18f),
            cornerRadius = CornerRadius(size.minDimension * 0.06f, size.minDimension * 0.06f),
            style = st,
        )
    }

    val PlusMark: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.10f
        drawLine(Color.White, Offset(center.x, size.height * 0.22f), Offset(center.x, size.height * 0.78f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.22f, center.y), Offset(size.width * 0.78f, center.y), sw, StrokeCap.Round)
    }

    val HandGesture: Painter = CrispVectorPainter {
        val st = strokeStyle(0.082f)
        // Stylized open palm + motion wave arc
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.30f, size.height * 0.44f),
            size = Size(size.width * 0.40f, size.height * 0.36f),
            cornerRadius = CornerRadius(size.minDimension * 0.14f, size.minDimension * 0.14f),
            style = st,
        )
        drawLine(Color.White, Offset(size.width * 0.34f, size.height * 0.44f), Offset(size.width * 0.34f, size.height * 0.22f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.46f, size.height * 0.44f), Offset(size.width * 0.46f, size.height * 0.17f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.58f, size.height * 0.44f), Offset(size.width * 0.58f, size.height * 0.20f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.69f, size.height * 0.46f), Offset(size.width * 0.69f, size.height * 0.28f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.30f, size.height * 0.62f), Offset(size.width * 0.18f, size.height * 0.48f), st.width, StrokeCap.Round)
        drawArc(
            color = Color.White,
            startAngle = 215f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(size.width * 0.14f, size.height * 0.08f),
            size = Size(size.width * 0.72f, size.height * 0.36f),
            style = Stroke(width = size.minDimension * 0.068f, cap = StrokeCap.Round),
        )
    }

    val ThumbsUp: Painter = CrispVectorPainter {
        val st = strokeStyle(0.084f)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.18f, size.height * 0.44f),
            size = Size(size.width * 0.18f, size.height * 0.36f),
            cornerRadius = CornerRadius(size.minDimension * 0.06f, size.minDimension * 0.06f),
            style = st,
        )
        val hand = Path().apply {
            moveTo(size.width * 0.36f, size.height * 0.46f)
            lineTo(size.width * 0.50f, size.height * 0.18f)
            lineTo(size.width * 0.58f, size.height * 0.18f)
            lineTo(size.width * 0.55f, size.height * 0.42f)
            lineTo(size.width * 0.78f, size.height * 0.42f)
            lineTo(size.width * 0.82f, size.height * 0.50f)
            lineTo(size.width * 0.75f, size.height * 0.78f)
            lineTo(size.width * 0.36f, size.height * 0.78f)
            close()
        }
        drawPath(hand, Color.White, style = st)
    }

    val ChevronDown: Painter = CrispVectorPainter {
        val sw = size.minDimension * 0.092f
        drawLine(Color.White, Offset(size.width * 0.24f, size.height * 0.38f), Offset(size.width * 0.50f, size.height * 0.66f), sw, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.50f, size.height * 0.66f), Offset(size.width * 0.76f, size.height * 0.38f), sw, StrokeCap.Round)
    }

    val Microphone: Painter = CrispVectorPainter {
        val st = strokeStyle(0.080f)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.38f, size.height * 0.14f),
            size = Size(size.width * 0.24f, size.height * 0.42f),
            cornerRadius = CornerRadius(size.minDimension * 0.12f, size.minDimension * 0.12f),
            style = st,
        )
        drawArc(
            color = Color.White,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(size.width * 0.26f, size.height * 0.28f),
            size = Size(size.width * 0.48f, size.height * 0.40f),
            style = st,
        )
        drawLine(Color.White, Offset(center.x, size.height * 0.68f), Offset(center.x, size.height * 0.84f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.34f, size.height * 0.84f), Offset(size.width * 0.66f, size.height * 0.84f), st.width, StrokeCap.Round)
    }

    val MicrophoneOff: Painter = CrispVectorPainter {
        val st = strokeStyle(0.080f)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.38f, size.height * 0.14f),
            size = Size(size.width * 0.24f, size.height * 0.42f),
            cornerRadius = CornerRadius(size.minDimension * 0.12f, size.minDimension * 0.12f),
            style = st,
        )
        drawArc(
            color = Color.White,
            startAngle = 18f,
            sweepAngle = 144f,
            useCenter = false,
            topLeft = Offset(size.width * 0.26f, size.height * 0.28f),
            size = Size(size.width * 0.48f, size.height * 0.40f),
            style = st,
        )
        drawLine(Color.White, Offset(center.x, size.height * 0.68f), Offset(center.x, size.height * 0.84f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.18f, size.height * 0.20f), Offset(size.width * 0.82f, size.height * 0.82f), st.width, StrokeCap.Round)
    }

    val SummonEye: Painter = CrispVectorPainter {
        val st = strokeStyle(0.080f)
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * 0.18f, size.height * 0.24f),
            size = Size(size.width * 0.64f, size.height * 0.46f),
            cornerRadius = CornerRadius(size.minDimension * 0.12f, size.minDimension * 0.12f),
            style = st,
        )
        drawLine(Color.White, Offset(center.x, size.height * 0.86f), Offset(center.x, size.height * 0.48f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.36f, size.height * 0.60f), Offset(center.x, size.height * 0.46f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.64f, size.height * 0.60f), Offset(center.x, size.height * 0.46f), st.width, StrokeCap.Round)
    }

    val TimelineSchedule: Painter = CrispVectorPainter {
        val st = strokeStyle(0.082f)
        drawLine(Color.White, Offset(size.width * 0.18f, size.height * 0.28f), Offset(size.width * 0.64f, size.height * 0.28f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.36f, size.height * 0.50f), Offset(size.width * 0.82f, size.height * 0.50f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.24f, size.height * 0.72f), Offset(size.width * 0.72f, size.height * 0.72f), st.width, StrokeCap.Round)
        drawCircle(Color.White, radius = size.minDimension * 0.06f, center = Offset(size.width * 0.78f, size.height * 0.28f))
        drawCircle(Color.White, radius = size.minDimension * 0.06f, center = Offset(size.width * 0.20f, size.height * 0.50f))
    }

    val ShieldAlert: Painter = CrispVectorPainter {
        val st = strokeStyle(0.080f)
        val p = Path().apply {
            moveTo(center.x, size.height * 0.14f)
            lineTo(size.width * 0.80f, size.height * 0.26f)
            lineTo(size.width * 0.76f, size.height * 0.58f)
            cubicTo(size.width * 0.72f, size.height * 0.74f, center.x, size.height * 0.86f, center.x, size.height * 0.86f)
            cubicTo(center.x, size.height * 0.86f, size.width * 0.28f, size.height * 0.74f, size.width * 0.24f, size.height * 0.58f)
            lineTo(size.width * 0.20f, size.height * 0.26f)
            close()
        }
        drawPath(p, Color.White, style = st)
        drawLine(Color.White, Offset(center.x, size.height * 0.36f), Offset(center.x, size.height * 0.54f), st.width, StrokeCap.Round)
        drawCircle(Color.White, radius = size.minDimension * 0.045f, center = Offset(center.x, size.height * 0.67f))
    }

    val UndoArrow: Painter = CrispVectorPainter {
        val st = strokeStyle(0.082f)
        drawArc(
            color = Color.White,
            startAngle = -140f,
            sweepAngle = 220f,
            useCenter = false,
            topLeft = Offset(size.width * 0.22f, size.height * 0.26f),
            size = Size(size.width * 0.56f, size.height * 0.52f),
            style = st,
        )
        drawLine(Color.White, Offset(size.width * 0.20f, size.height * 0.38f), Offset(size.width * 0.34f, size.height * 0.24f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.20f, size.height * 0.38f), Offset(size.width * 0.36f, size.height * 0.44f), st.width, StrokeCap.Round)
    }

    val PauseCircle: Painter = CrispVectorPainter {
        val st = strokeStyle(0.080f)
        drawCircle(Color.White, radius = size.minDimension * 0.36f, center = center, style = st)
        drawLine(Color.White, Offset(size.width * 0.42f, size.height * 0.36f), Offset(size.width * 0.42f, size.height * 0.64f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.58f, size.height * 0.36f), Offset(size.width * 0.58f, size.height * 0.64f), st.width, StrokeCap.Round)
    }
}
