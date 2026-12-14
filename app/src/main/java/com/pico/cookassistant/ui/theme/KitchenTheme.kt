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

/**
 * Dynamic Dish-Adaptive 3D Liquid Glass Palette.
 * Automatically derived from the dish's real photograph (HSV center-crop chromatic extraction)
 * with instant semantic culinary hue fallback before the photo finishes decoding.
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

    fun fromHue(hueDeg: Float, saturation: Float = 0.58f): DishGlassPalette {
        val clampedH = ((hueDeg % 360f) + 360f) % 360f
        val clampedS = saturation.coerceIn(0.42f, 0.72f)
        val hsv = floatArrayOf(clampedH, clampedS, 0.96f)
        val argb = android.graphics.Color.HSVToColor(hsv)
        val r = android.graphics.Color.red(argb) / 255f
        val g = android.graphics.Color.green(argb) / 255f
        val b = android.graphics.Color.blue(argb) / 255f
        val accent = Color(r, g, b, 1f, ColorSpaces.DisplayP3)

        // Rich deeper jewel-ink tone for crisp text legibility on PICO OS 6 bright translucent frosted glass
        val textVal = if (clampedH in 38f..175f) 0.54f else 0.64f
        val textSat = (clampedS + 0.18f).coerceIn(0.64f, 0.88f)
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
            glow = Color(r, g, b, 0.22f, ColorSpaces.DisplayP3),
            rim = Color(r, g, b, 0.62f, ColorSpaces.DisplayP3),
            pillBg = Color(r, g, b, 0.18f, ColorSpaces.DisplayP3),
            ambientWash = Color(r, g, b, 0.15f, ColorSpaces.DisplayP3),
        )
    }

    /**
     * Extracts the dominant appetizing culinary hue from the center 70% of a dish photograph,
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
                // Focus on chromatic food pixels; skip dark slate plates & blown-out highlights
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
            val avgSat = (binSatSums[bestBin] / bestWeight).coerceIn(0.45f, 0.70f)
            extractedPalettes[cacheKey] = fromHue(avgHue, avgSat)
        }
    }

    /**
     * Resolves the best available 3D glass palette for [recipe]:
     * 1) Real extracted chromatic palette from the loaded dish photograph if available.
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
                fromHue(11f, 0.64f) // Warm ruby coral
            listOf("可乐", "红烧", "卤", "酱", "照烧", "糖醋", "排骨", "牛肉", "牛腩", "焖").any { text.contains(it) } ->
                fromHue(28f, 0.60f) // Caramelized amber bronze
            listOf("西兰花", "青菜", "菠菜", "青椒", "黄瓜", "毛豆", "蒜蓉", "葱油", "芹菜", "翠").any { text.contains(it) } ->
                fromHue(146f, 0.54f) // Fresh emerald jade
            listOf("清蒸", "鲈鱼", "白切", "海鲜", "清炖", "冬瓜", "豆腐", "鱼汤", "银耳").any { text.contains(it) } ->
                fromHue(196f, 0.48f) // Serene glacial pearl-cyan
            listOf("土豆", "鸡蛋", "滑蛋", "咖喱", "玉米", "金汤", "酸汤", "柠檬", "酸辣").any { text.contains(it) } ->
                fromHue(44f, 0.62f) // Sunlit saffron gold
            listOf("茄子", "紫薯", "芋头", "蓝莓", "红酒").any { text.contains(it) } ->
                fromHue(286f, 0.48f) // Soft amethyst plum
            else -> fromHue(30f, 0.54f)
        }
    }

    fun defaultNeutralPalette(): DishGlassPalette = DishGlassPalette(
        accent = KitchenColors.ChampagneAccent,
        textAccent = KitchenColors.ChampagneText,
        glow = KitchenColors.ChampagneSoft,
        rim = KitchenColors.ChampagneBorder,
        pillBg = KitchenColors.ChampagneSoft,
        ambientWash = Color(244 / 255f, 174 / 255f, 114 / 255f, 0.08f, ColorSpaces.DisplayP3),
    )
}

/**
 * Luminous 3D Spatial Glass palette (Display-P3) designed to harmonize with PICO OS 6
 * native frosted-glass containers (`materialbackground = 1` & `Material.Regular`).
 */
object KitchenColors {
    val InkDark = Color(
        red = 18 / 255f,
        green = 20 / 255f,
        blue = 26 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )

    val PearlPrimary = Color(
        red = 248 / 255f,
        green = 249 / 255f,
        blue = 252 / 255f,
        alpha = 238 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )

    val ChampagneAccent = Color(
        red = 244 / 255f,
        green = 174 / 255f,
        blue = 114 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    // High-contrast readable ink variants for small labels on bright PICO frosted glass
    val ChampagneText = Color(
        red = 184 / 255f,
        green = 94 / 255f,
        blue = 24 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val AmberText = Color(
        red = 166 / 255f,
        green = 98 / 255f,
        blue = 12 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val IceText = Color(
        red = 22 / 255f,
        green = 110 / 255f,
        blue = 188 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val ChampagneSoft = Color(
        red = 244 / 255f,
        green = 174 / 255f,
        blue = 114 / 255f,
        alpha = 42 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val ChampagneBorder = Color(
        red = 250 / 255f,
        green = 198 / 255f,
        blue = 148 / 255f,
        alpha = 148 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )

    // Ultra-transmissive optical crystal glass layers (real VST kitchen light transmits directly through)
    val GlassFrostTop = Color(1f, 1f, 1f, 0.11f, ColorSpaces.DisplayP3)
    val GlassFrostMid = Color(1f, 1f, 1f, 0.035f, ColorSpaces.DisplayP3)
    val GlassFrostBottom = Color(1f, 1f, 1f, 0.018f, ColorSpaces.DisplayP3)

    val GlassElevatedTop = Color(1f, 1f, 1f, 0.16f, ColorSpaces.DisplayP3)
    val GlassElevatedBottom = Color(1f, 1f, 1f, 0.042f, ColorSpaces.DisplayP3)

    val GlassWell = Color(10 / 255f, 14 / 255f, 22 / 255f, 0.20f, ColorSpaces.DisplayP3)
    val GlassControlFill = Color(1f, 1f, 1f, 0.11f, ColorSpaces.DisplayP3)
    val GlassControlSubtle = Color(1f, 1f, 1f, 0.06f, ColorSpaces.DisplayP3)

    // Chromatic prism dispersion & Fresnel rim reflection hues
    val SpecularHighlight = Color(1f, 1f, 1f, 0.72f, ColorSpaces.DisplayP3)
    val SpecularMid = Color(1f, 1f, 1f, 0.14f, ColorSpaces.DisplayP3)
    val SpecularBounce = Color(1f, 1f, 1f, 0.34f, ColorSpaces.DisplayP3)
    val PrismCyan = Color(154 / 255f, 228 / 255f, 255 / 255f, 0.44f, ColorSpaces.DisplayP3)
    val PrismWarm = Color(255 / 255f, 222 / 255f, 182 / 255f, 0.36f, ColorSpaces.DisplayP3)

    val SageCrystal = Color(
        red = 30 / 255f,
        green = 166 / 255f,
        blue = 112 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val SageBright = Color(
        red = 116 / 255f,
        green = 228 / 255f,
        blue = 176 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val SageGlow = Color(30 / 255f, 166 / 255f, 112 / 255f, 0.16f, ColorSpaces.DisplayP3)

    @Composable
    fun adaptiveSage(): Color = if (isSystemInDarkTheme()) SageBright else SageCrystal

    @Composable
    fun adaptiveChampagne(): Color = if (isSystemInDarkTheme()) ChampagneAccent else ChampagneText

    @Composable
    fun adaptiveAmber(): Color = if (isSystemInDarkTheme()) HoneyAmber else AmberText

    @Composable
    fun adaptiveIce(): Color = if (isSystemInDarkTheme()) IceMist else IceText

    val HoneyAmber = Color(
        red = 248 / 255f,
        green = 200 / 255f,
        blue = 108 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )

    val RoseAlert = Color(
        red = 255 / 255f,
        green = 112 / 255f,
        blue = 128 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val RoseGlow = Color(255 / 255f, 112 / 255f, 128 / 255f, 0.20f, ColorSpaces.DisplayP3)

    val IceMist = Color(
        red = 136 / 255f,
        green = 208 / 255f,
        blue = 255 / 255f,
        alpha = 255 / 255f,
        colorSpace = ColorSpaces.DisplayP3,
    )
    val IceGlow = Color(136 / 255f, 208 / 255f, 255 / 255f, 0.15f, ColorSpaces.DisplayP3)

    fun visualTagPalette(tag: ActionVisualTag): Pair<Color, Color> = when (tag) {
        ActionVisualTag.PREP -> IceMist to Color(102 / 255f, 184 / 255f, 255 / 255f, 0.18f, ColorSpaces.DisplayP3)
        ActionVisualTag.BOIL -> Color(104 / 255f, 226 / 255f, 220 / 255f, 1f, ColorSpaces.DisplayP3) to
            Color(104 / 255f, 226 / 255f, 220 / 255f, 0.18f, ColorSpaces.DisplayP3)
        ActionVisualTag.STEAM -> Color(162 / 255f, 218 / 255f, 255 / 255f, 1f, ColorSpaces.DisplayP3) to
            Color(162 / 255f, 218 / 255f, 255 / 255f, 0.18f, ColorSpaces.DisplayP3)
        ActionVisualTag.SIMMER -> HoneyAmber to Color(248 / 255f, 196 / 255f, 104 / 255f, 0.18f, ColorSpaces.DisplayP3)
        ActionVisualTag.SAUCE -> ChampagneAccent to Color(244 / 255f, 152 / 255f, 102 / 255f, 0.20f, ColorSpaces.DisplayP3)
        ActionVisualTag.PLATE -> SageCrystal to Color(116 / 255f, 228 / 255f, 176 / 255f, 0.18f, ColorSpaces.DisplayP3)
        ActionVisualTag.FRY -> RoseAlert to Color(255 / 255f, 128 / 255f, 118 / 255f, 0.19f, ColorSpaces.DisplayP3)
    }

    fun dishAuraColor(seed: String): Color {
        val palette = listOf(
            Color(244 / 255f, 174 / 255f, 114 / 255f, 0.22f, ColorSpaces.DisplayP3),
            Color(136 / 255f, 208 / 255f, 255 / 255f, 0.20f, ColorSpaces.DisplayP3),
            Color(116 / 255f, 228 / 255f, 176 / 255f, 0.20f, ColorSpaces.DisplayP3),
            Color(210 / 255f, 170 / 255f, 255 / 255f, 0.19f, ColorSpaces.DisplayP3),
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
 * Optical Translucent Refractive Glass modifier for PICO OS 6:
 * - Activates native compositor frosted-glass refraction & ambient light highlights
 *   (`Material.Thin` + `MaterialHighlight.Visible`) so real room lighting refracts through each card.
 * - Adds razor-sharp Fresnel chromatic dispersion edge bevels + diagonal caustic light sweep.
 * - On interactive cards, attaches native 90Hz compositor hover light-pool tracking (`spatialHoverEffect()`).
 */
fun Modifier.liquidGlassSurface(
    elevationZ: Float = 8f,
    cornerRadius: Dp = 24.dp,
    tone: GlassSurfaceTone = GlassSurfaceTone.STANDARD,
    interactiveHover: Boolean = false,
    hoverScale: Float = 1.018f,
    customAccent: Color? = null,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = when {
        customAccent != null && tone == GlassSurfaceTone.ELEVATED -> Brush.linearGradient(
            0f to customAccent.copy(alpha = 0.14f),
            0.38f to KitchenColors.GlassFrostTop,
            0.76f to KitchenColors.GlassFrostBottom,
            1f to customAccent.copy(alpha = 0.05f),
        )
        customAccent != null -> Brush.linearGradient(
            0f to customAccent.copy(alpha = 0.09f),
            0.46f to KitchenColors.GlassFrostMid,
            1f to KitchenColors.GlassFrostBottom,
        )
        tone == GlassSurfaceTone.STANDARD -> Brush.linearGradient(
            0f to KitchenColors.GlassFrostTop,
            0.42f to KitchenColors.GlassFrostMid,
            1f to KitchenColors.GlassFrostBottom,
        )
        tone == GlassSurfaceTone.ELEVATED -> Brush.linearGradient(
            0f to KitchenColors.GlassElevatedTop,
            0.45f to KitchenColors.GlassFrostTop,
            1f to KitchenColors.GlassElevatedBottom,
        )
        tone == GlassSurfaceTone.RECESSED -> Brush.linearGradient(
            0f to KitchenColors.GlassWell,
            1f to Color(10 / 255f, 14 / 255f, 22 / 255f, 0.10f, ColorSpaces.DisplayP3),
        )
        tone == GlassSurfaceTone.ACCENT_WARM -> Brush.linearGradient(
            0f to Color(255 / 255f, 206 / 255f, 158 / 255f, 0.16f, ColorSpaces.DisplayP3),
            0.52f to KitchenColors.ChampagneSoft.copy(alpha = 0.09f),
            1f to KitchenColors.GlassFrostBottom,
        )
        tone == GlassSurfaceTone.ACCENT_SAGE -> Brush.linearGradient(
            0f to Color(140 / 255f, 240 / 255f, 194 / 255f, 0.15f, ColorSpaces.DisplayP3),
            0.55f to KitchenColors.SageGlow.copy(alpha = 0.09f),
            1f to KitchenColors.GlassFrostBottom,
        )
        tone == GlassSurfaceTone.ACCENT_ROSE -> Brush.linearGradient(
            0f to Color(255 / 255f, 134 / 255f, 146 / 255f, 0.20f, ColorSpaces.DisplayP3),
            0.55f to KitchenColors.RoseGlow.copy(alpha = 0.12f),
            1f to KitchenColors.GlassFrostBottom,
        )
        else -> Brush.linearGradient(
            0f to Color(156 / 255f, 218 / 255f, 255 / 255f, 0.15f, ColorSpaces.DisplayP3),
            0.55f to KitchenColors.IceGlow.copy(alpha = 0.09f),
            1f to KitchenColors.GlassFrostBottom,
        )
    }

    // Prismatic Fresnel dispersion rim: bright top-left specular -> subtle chromatic refraction -> bottom ambient bounce
    val rimBrush = when {
        customAccent != null -> Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.78f),
            0.22f to customAccent.copy(alpha = 0.66f),
            0.52f to KitchenColors.PrismCyan.copy(alpha = 0.22f),
            0.78f to customAccent.copy(alpha = 0.20f),
            1f to Color.White.copy(alpha = 0.42f),
        )
        tone == GlassSurfaceTone.RECESSED -> Brush.linearGradient(
            0f to Color(1f, 1f, 1f, 0.16f),
            0.5f to Color(1f, 1f, 1f, 0.04f),
            1f to Color(1f, 1f, 1f, 0.12f),
        )
        tone == GlassSurfaceTone.ACCENT_WARM -> Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.74f),
            0.35f to KitchenColors.ChampagneBorder,
            0.75f to KitchenColors.PrismWarm,
            1f to Color.White.copy(alpha = 0.34f),
        )
        tone == GlassSurfaceTone.ACCENT_SAGE -> Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.72f),
            0.35f to Color(116 / 255f, 228 / 255f, 176 / 255f, 0.56f, ColorSpaces.DisplayP3),
            0.72f to KitchenColors.PrismCyan.copy(alpha = 0.26f),
            1f to Color.White.copy(alpha = 0.32f),
        )
        tone == GlassSurfaceTone.ACCENT_ROSE -> Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.76f),
            0.38f to Color(255 / 255f, 112 / 255f, 128 / 255f, 0.62f, ColorSpaces.DisplayP3),
            1f to Color(255 / 255f, 182 / 255f, 190 / 255f, 0.36f, ColorSpaces.DisplayP3),
        )
        tone == GlassSurfaceTone.ACCENT_ICE -> Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.74f),
            0.35f to KitchenColors.PrismCyan,
            0.75f to Color(136 / 255f, 208 / 255f, 255 / 255f, 0.26f, ColorSpaces.DisplayP3),
            1f to Color.White.copy(alpha = 0.34f),
        )
        tone == GlassSurfaceTone.ELEVATED -> Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.78f),
            0.24f to KitchenColors.PrismCyan.copy(alpha = 0.34f),
            0.52f to KitchenColors.SpecularMid,
            0.80f to KitchenColors.PrismWarm.copy(alpha = 0.28f),
            1f to Color.White.copy(alpha = 0.44f),
        )
        else -> Brush.linearGradient(
            0f to KitchenColors.SpecularHighlight,
            0.26f to KitchenColors.PrismCyan.copy(alpha = 0.26f),
            0.55f to KitchenColors.SpecularMid,
            0.82f to KitchenColors.PrismWarm.copy(alpha = 0.20f),
            1f to KitchenColors.SpecularBounce,
        )
    }

    val topSheenColor = customAccent ?: Color.White
    val topSheenAlpha = when {
        customAccent != null -> 0.14f
        tone == GlassSurfaceTone.RECESSED -> 0.02f
        tone == GlassSurfaceTone.ELEVATED -> 0.13f
        else -> 0.09f
    }

    val useHardwareGlass = tone != GlassSurfaceTone.RECESSED
    // The card ITSELF floats directly in 3D stereo space via zOffset (no second stacked backing shell!)
    val stereoZPx = if (tone == GlassSurfaceTone.RECESSED) 0f else (elevationZ * 3.4f).coerceIn(16f, 96f)
    val withMaterial = if (useHardwareGlass) {
        this
            .zOffset { stereoZPx }
            .clip(shape)
            .backgroundMaterial(
                enable = true,
                style = Material.Thin,
                highlight = MaterialHighlight.Visible,
            )
    } else {
        this
            .zOffset { stereoZPx }
            .clip(shape)
    }

    val base = withMaterial
        .background(fillBrush, shape)
        .drawBehind {
            // 1. Subtle overhead ambient specular light bloom on the card's own glass surface
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        topSheenColor.copy(alpha = topSheenAlpha),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.15f, -size.height * 0.04f),
                    radius = (size.width * 0.68f).coerceAtLeast(120f),
                ),
            )
            // 2. Whisper-subtle diagonal caustic refraction across the single glass plane (no inner double borders!)
            if (tone != GlassSurfaceTone.RECESSED) {
                drawRect(
                    brush = Brush.linearGradient(
                        0.00f to Color.Transparent,
                        0.28f to Color.Transparent,
                        0.40f to Color.White.copy(alpha = 0.075f),
                        0.48f to (customAccent ?: KitchenColors.PrismCyan).copy(alpha = 0.04f),
                        0.58f to Color.Transparent,
                        1.00f to Color.Transparent,
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.85f, size.height * 0.95f),
                    ),
                )
            }
        }
        // Single seamless razor-fine Fresnel edge right on the card's outer contour
        .border(width = 1.dp, brush = rimBrush, shape = shape)

    return if (interactiveHover) {
        base
            .spatialHoverEffect()
            .spatialHoverEffect { ctx ->
                animation(spring(dampingRatio = 0.84f, stiffness = 1280f, delayMillis = 0)) {
                    scale(if (ctx.isActive) hoverScale else 1f, origin = TransformOrigin.Center)
                }
            }
    } else {
        base
    }
}

/**
 * Single-body Optical MR Passthrough Glass Specular Overlay:
 * Layers seamlessly onto PICO OS 6's native `AttachmentPanelStyle(Material.Regular, MaterialHighlight.Visible)`
 * with zero concentric double borders so the panel itself reads as one unified piece of 3D optical glass.
 */
fun Modifier.mrGlassSpecularOverlay(
    cornerRadius: Dp = 28.dp,
    accentRim: Color? = null,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = if (accentRim != null) {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.78f),
            0.26f to accentRim.copy(alpha = 0.66f),
            0.55f to KitchenColors.PrismCyan.copy(alpha = 0.24f),
            0.82f to accentRim.copy(alpha = 0.22f),
            1f to Color.White.copy(alpha = 0.40f),
        )
    } else {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.72f),
            0.28f to KitchenColors.PrismCyan.copy(alpha = 0.30f),
            0.56f to Color.White.copy(alpha = 0.10f),
            0.82f to KitchenColors.PrismWarm.copy(alpha = 0.24f),
            1f to Color.White.copy(alpha = 0.36f),
        )
    }
    return this
        .drawBehind {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (accentRim ?: Color.White).copy(alpha = 0.13f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.16f, -size.height * 0.04f),
                    radius = (size.width * 0.76f).coerceAtLeast(140f),
                ),
            )
            drawRect(
                brush = Brush.linearGradient(
                    0.00f to Color.Transparent,
                    0.30f to Color.Transparent,
                    0.42f to Color.White.copy(alpha = 0.07f),
                    0.50f to (accentRim ?: KitchenColors.PrismCyan).copy(alpha = 0.04f),
                    0.60f to Color.Transparent,
                    1.00f to Color.Transparent,
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.82f, size.height * 0.90f),
                ),
            )
        }
        .border(1.dp, rimBrush, shape)
}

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
        val st = strokeStyle(0.084f)
        drawCircle(Color.White, radius = size.minDimension * 0.30f, center = Offset(center.x, size.height * 0.54f), style = st)
        drawLine(Color.White, Offset(size.width * 0.20f, size.height * 0.26f), Offset(size.width * 0.34f, size.height * 0.16f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(size.width * 0.80f, size.height * 0.26f), Offset(size.width * 0.66f, size.height * 0.16f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(center.x, size.height * 0.54f), Offset(center.x, size.height * 0.36f), st.width, StrokeCap.Round)
        drawLine(Color.White, Offset(center.x, size.height * 0.54f), Offset(size.width * 0.63f, size.height * 0.58f), st.width, StrokeCap.Round)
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
}
