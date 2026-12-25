package app.duely.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

val CardHeight = 322.dp
val CardMargin = 24.dp
val CardCorner = 16.dp

fun Modifier.cardBounds(cardTop: Dp) =
    offset(y = cardTop).padding(horizontal = CardMargin).fillMaxWidth().height(CardHeight)

class CalendarGeometry(density: Density, val width: Float, val rows: Int) {
    private val unit = density.density
    private val side = 39f * unit
    private val pitchX = (width - side * 2f) / 6f
    private val pitchY = (if (rows > 5) 37f else 44.5f) * unit
    private val firstRow = (if (rows > 5) 103f else 107f) * unit

    val titleY = 34f * unit
    val titleX = 20f * unit
    val weekdayY = 67f * unit
    val stickerSide = 30f * unit

    fun columnX(column: Int) = side + pitchX * column

    fun rowY(row: Int) = firstRow + pitchY * row

    fun cellAt(point: Offset): Int? {
        val column = ((point.x - side) / pitchX).roundToInt()
        val row = ((point.y - firstRow) / pitchY).roundToInt()
        if (column !in 0..6 || row !in 0 until rows || point.y < firstRow - pitchY / 2f) return null
        return row * 7 + column
    }
}
