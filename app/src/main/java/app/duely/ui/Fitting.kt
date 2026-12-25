package app.duely.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density

inline fun Modifier.onlyWhen(active: Boolean, block: Modifier.() -> Modifier): Modifier =
    if (active) block() else this

fun Modifier.fadingEdges(top: Density.() -> Float, bottom: Density.() -> Float) = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val above = top()
        val below = bottom()
        if (above > 0f) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = above),
                size = Size(size.width, above),
                blendMode = BlendMode.DstIn,
            )
        }
        if (below > 0f) {
            val start = size.height - below
            drawRect(
                Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = start, endY = size.height),
                topLeft = Offset(0f, start),
                size = Size(size.width, below),
                blendMode = BlendMode.DstIn,
            )
        }
    }

fun Modifier.shrinkToWidth() = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val width = minOf(content.width, constraints.maxWidth)
    val zoom = if (content.width > width) width.toFloat() / content.width else 1f
    layout(width, content.height) {
        content.placeWithLayer((width - content.width) / 2, 0) {
            scaleX = zoom
            scaleY = zoom
        }
    }
}
