package com.multitwitch.android.layout

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CellRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)

data class GridLayoutResult(
    val columns: Int,
    val rows: Int,
    val cellWidth: Int,
    val cellHeight: Int,
    val rects: List<CellRect>
)

/**
 * Port of MultiTwitch's optimize_size() algorithm.
 * Maximizes the 16:9 area of each stream within the available viewport while keeping all
 * streams identically sized and centering both the grid and any partial last row.
 */
object GridLayoutCalculator {
    const val DEFAULT_ASPECT_RATIO = 16f / 9f

    fun calculate(
        streamCount: Int,
        containerWidth: Int,
        containerHeight: Int,
        spacingPx: Int = 0,
        aspectRatio: Float = DEFAULT_ASPECT_RATIO
    ): GridLayoutResult {
        if (streamCount <= 0 || containerWidth <= 0 || containerHeight <= 0) {
            return GridLayoutResult(0, 0, 0, 0, emptyList())
        }

        var bestCols = 1
        var bestRows = streamCount
        var bestCellW = 0f
        var bestCellH = 0f
        var bestArea = -1f

        for (cols in 1..streamCount) {
            val rows = ceil(streamCount.toDouble() / cols.toDouble()).toInt()
            val totalSpacingX = spacingPx * (cols - 1)
            val totalSpacingY = spacingPx * (rows - 1)
            val availW = max(1f, (containerWidth - totalSpacingX).toFloat() / cols)
            val availH = max(1f, (containerHeight - totalSpacingY).toFloat() / rows)

            val candidateW: Float
            val candidateH: Float
            if (availW / availH > aspectRatio) {
                candidateH = availH
                candidateW = candidateH * aspectRatio
            } else {
                candidateW = availW
                candidateH = candidateW / aspectRatio
            }

            val area = candidateW * candidateH
            if (area > bestArea) {
                bestArea = area
                bestCols = cols
                bestRows = rows
                bestCellW = candidateW
                bestCellH = candidateH
            }
        }

        val cellW = max(1, floor(bestCellW).toInt())
        val cellH = max(1, floor(bestCellH).toInt())

        val totalGridHeight = bestRows * cellH + spacingPx * (bestRows - 1)
        val startY = max(0, ((containerHeight - totalGridHeight) / 2f).roundToInt())

        val rects = ArrayList<CellRect>(streamCount)
        for (index in 0 until streamCount) {
            val row = index / bestCols
            val col = index % bestCols
            val itemsInThisRow = min(bestCols, streamCount - row * bestCols)
            val rowWidth = itemsInThisRow * cellW + spacingPx * (itemsInThisRow - 1)
            val rowStartX = max(0, ((containerWidth - rowWidth) / 2f).roundToInt())

            val left = rowStartX + col * (cellW + spacingPx)
            val top = startY + row * (cellH + spacingPx)
            rects.add(CellRect(left = left, top = top, width = cellW, height = cellH))
        }

        return GridLayoutResult(
            columns = bestCols,
            rows = bestRows,
            cellWidth = cellW,
            cellHeight = cellH,
            rects = rects
        )
    }
}
