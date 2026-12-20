package com.gagan.growth.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb

object HeatmapColors {
    val Level0 = Color(0xFF232327)
    val Level1 = Color(0xFF184F95)
    val Level2 = Color(0xFF256ABF)
    val Level3 = Color(0xFF3987E5)
    val Level4 = Color(0xFF86B6EF)

    val Levels = listOf(Level0, Level1, Level2, Level3, Level4)

    val LevelHexStrings = listOf(
        "#232327",
        "#184F95",
        "#256ABF",
        "#3987E5",
        "#86B6EF"
    )

    val LevelIntColors = listOf(
        0xFF232327.toInt(),
        0xFF184F95.toInt(),
        0xFF256ABF.toInt(),
        0xFF3987E5.toInt(),
        0xFF86B6EF.toInt()
    )

    fun colorForLevel(level: Int): Color = Levels[level.coerceIn(0, 4)]

    /**
     * Generates a 5-step dark heatmap color scale tinted in [baseColor].
     * Used for per-dimension heatmaps in Growth cards, Dimension Detail, Goal Detail, Analytics, and the widget.
     */
    fun scaleForColor(baseColor: Color): List<Color> {
        return listOf(
            Level0,
            lerp(Level0, baseColor, 0.35f),
            lerp(Level0, baseColor, 0.62f),
            baseColor,
            lerp(baseColor, Color.White, 0.32f)
        )
    }

    fun scaleForHex(hex: String): List<Color> = scaleForColor(parseColor(hex))

    fun scaleIntColorsForHex(hex: String): List<Int> = scaleForHex(hex).map { it.toArgb() }

    val DimensionPalette = listOf(
        "#3987E5",
        "#A371F7",
        "#F778BA",
        "#FF7B72",
        "#FFA657",
        "#D29922",
        "#3FB950",
        "#56D364",
        "#39C5CF",
        "#86B6EF",
        "#DB61A2",
        "#898781"
    )

    fun parseColor(hex: String, fallback: Color = Color(0xFF3987E5)): Color {
        return try {
            val cleanHex = hex.removePrefix("#")
            val colorInt = if (cleanHex.length == 6) {
                (0xFF000000 or cleanHex.toLong(16)).toInt()
            } else {
                cleanHex.toLong(16).toInt()
            }
            Color(colorInt)
        } catch (e: Exception) {
            fallback
        }
    }
}
