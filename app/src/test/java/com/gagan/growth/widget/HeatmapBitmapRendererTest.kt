package com.gagan.growth.widget

import com.gagan.growth.domain.model.WeekStartDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HeatmapBitmapRendererTest {

    private val today = LocalDate.of(2026, 10, 18) // Sunday
    private val todayEpoch = today.toEpochDay()

    @Test
    fun testBitmapDimensionsWithinCaps() {
        val bitmap = HeatmapBitmapRenderer.render(
            data = emptyMap(),
            widthPx = 400,
            heightPx = 150,
            todayEpochDay = todayEpoch
        )
        assertNotNull(bitmap)
        assertEquals(400, bitmap.width)
        assertEquals(150, bitmap.height)
    }

    @Test
    fun testBitmapDimensionsCappedAtMax() {
        val bitmap = HeatmapBitmapRenderer.render(
            data = emptyMap(),
            widthPx = 800, // Exceeds 600
            heightPx = 400, // Exceeds 240
            todayEpochDay = todayEpoch
        )
        assertNotNull(bitmap)
        assertEquals(HeatmapBitmapRenderer.MAX_WIDTH_PX, bitmap.width)
        assertEquals(HeatmapBitmapRenderer.MAX_HEIGHT_PX, bitmap.height)
    }

    @Test
    fun testPixelColorsForDifferentLevels() {
        val theme = HeatmapRenderTheme()
        val yesterday = today.minusDays(1)
        val data = mapOf(
            todayEpoch to 4,
            yesterday.toEpochDay() to 2
        )

        val bitmap = HeatmapBitmapRenderer.render(
            data = data,
            widthPx = 300,
            heightPx = 120,
            todayEpochDay = todayEpoch,
            weekStartDay = WeekStartDay.MONDAY,
            theme = theme
        )

        assertNotNull(bitmap)
        // Verify bitmap has drawn content (not all blank)
        var hasDrawnPixels = false
        for (x in 0 until bitmap.width step 10) {
            for (y in 0 until bitmap.height step 10) {
                if (bitmap.getPixel(x, y) != 0) {
                    hasDrawnPixels = true
                    break
                }
            }
        }
        assertTrue(hasDrawnPixels)
    }
}
