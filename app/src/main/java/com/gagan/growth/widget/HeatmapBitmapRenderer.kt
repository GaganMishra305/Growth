package com.gagan.growth.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.gagan.growth.domain.model.WeekStartDay
import java.time.DayOfWeek
import java.time.LocalDate

data class HeatmapRenderTheme(
    val backgroundColor: Int = 0xFF0D1117.toInt(),
    val borderColor: Int = 0xFF30363D.toInt(),
    val levelColors: List<Int> = listOf(
        0xFF161B22.toInt(), // L0
        0xFF0C2D6B.toInt(), // L1
        0xFF1158C7.toInt(), // L2
        0xFF388BFD.toInt(), // L3
        0xFF79C0FF.toInt()  // L4
    ),
    val todayOutlineColor: Int = 0xFFE6EDF3.toInt(),
    val drawCardFrame: Boolean = true,
    val paddingPx: Float = 12f,
    val cellGapPx: Float = 2f
)

object HeatmapBitmapRenderer {

    const val MAX_WIDTH_PX = 600
    const val MAX_HEIGHT_PX = 240
    const val NUM_ROWS = 7
    const val CELL_GAP_PX = 2f

    /**
     * Renders a contribution heatmap grid to a Bitmap.
     * The grid ends at the current week on the rightmost side.
     *
     * When [HeatmapRenderTheme.drawCardFrame] is false, the bitmap background is transparent
     * so it blends cleanly into a RemoteViews card container without double padding or borders.
     */
    fun render(
        data: Map<Long, Int>, // epochDay -> heatLevel (0..4)
        widthPx: Int,
        heightPx: Int,
        todayEpochDay: Long,
        weekStartDay: WeekStartDay = WeekStartDay.MONDAY,
        theme: HeatmapRenderTheme = HeatmapRenderTheme()
    ): Bitmap {
        val w = widthPx.coerceIn(40, MAX_WIDTH_PX)
        val h = heightPx.coerceIn(40, MAX_HEIGHT_PX)

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (theme.drawCardFrame) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.backgroundColor
                style = Paint.Style.FILL
            }
            val cardRect = RectF(0f, 0f, w.toFloat(), h.toFloat())
            canvas.drawRoundRect(cardRect, 16f, 16f, bgPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.borderColor
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRoundRect(cardRect, 16f, 16f, borderPaint)
        }

        val pad = theme.paddingPx.coerceAtLeast(0f)
        val gap = theme.cellGapPx.coerceAtLeast(1f)
        val availableHeight = (h - pad * 2f).coerceAtLeast(14f)
        val cellSize = ((availableHeight - gap * (NUM_ROWS - 1)) / NUM_ROWS).coerceAtLeast(3f)
        val step = cellSize + gap

        val availableWidth = (w - pad * 2f).coerceAtLeast(cellSize)
        val numWeeks = ((availableWidth + gap) / step).toInt().coerceAtLeast(1)

        // Right-align grid cleanly inside the available width so the current week hugs the right edge.
        val gridTotalWidth = numWeeks * cellSize + (numWeeks - 1) * gap
        val startX = if (theme.drawCardFrame) {
            pad
        } else {
            ((w - gridTotalWidth) / 2f).coerceAtLeast(0f)
        }
        val gridTotalHeight = NUM_ROWS * cellSize + (NUM_ROWS - 1) * gap
        val startY = ((h - gridTotalHeight) / 2f).coerceAtLeast(0f)

        val today = LocalDate.ofEpochDay(todayEpochDay)
        val todayDow = today.dayOfWeek
        val todayRowIndex = when (weekStartDay) {
            WeekStartDay.MONDAY -> todayDow.value - 1
            WeekStartDay.SUNDAY -> if (todayDow == DayOfWeek.SUNDAY) 0 else todayDow.value
        }
        val currentWeekStartDate = today.minusDays(todayRowIndex.toLong())

        val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val todayOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (cellSize * 0.14f).coerceIn(1.2f, 2.5f)
            color = theme.todayOutlineColor
        }
        val futureColor = (theme.levelColors[0] and 0x00FFFFFF) or 0x44000000
        val cornerRadius = (cellSize * 0.24f).coerceAtLeast(1.5f)

        for (colFromRight in 0 until numWeeks) {
            val weekIndex = numWeeks - 1 - colFromRight
            val left = startX + weekIndex * step
            val weekStartDate = currentWeekStartDate.minusWeeks(colFromRight.toLong())

            for (row in 0 until NUM_ROWS) {
                val cellDate = weekStartDate.plusDays(row.toLong())
                val top = startY + row * step
                val cellRect = RectF(left, top, left + cellSize, top + cellSize)

                if (cellDate.isAfter(today)) {
                    cellPaint.color = futureColor
                    canvas.drawRoundRect(cellRect, cornerRadius, cornerRadius, cellPaint)
                } else {
                    val epochDay = cellDate.toEpochDay()
                    val level = (data[epochDay] ?: 0).coerceIn(0, 4)
                    cellPaint.color = theme.levelColors[level]
                    canvas.drawRoundRect(cellRect, cornerRadius, cornerRadius, cellPaint)

                    if (epochDay == todayEpochDay) {
                        val inset = todayOutlinePaint.strokeWidth / 2f
                        val outlineRect = RectF(
                            left + inset,
                            top + inset,
                            left + cellSize - inset,
                            top + cellSize - inset
                        )
                        canvas.drawRoundRect(outlineRect, cornerRadius, cornerRadius, todayOutlinePaint)
                    }
                }
            }
        }

        return bitmap
    }
}
