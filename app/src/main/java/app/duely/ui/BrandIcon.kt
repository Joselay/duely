package app.duely.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.duely.Brand
import app.duely.BrandGlyphs
import app.duely.Subscription
import app.duely.initialOf

private const val NameComUnit = 180f

private val NameComPath by lazy(LazyThreadSafetyMode.NONE) {
    PathParser().parsePathString(BrandGlyphs.NameCom).toPath()
}

private val CustomColors = listOf(
    Color(0xFF5B5BD6),
    Color(0xFFE5484D),
    Color(0xFF12A594),
    Color(0xFFF76B15),
    Color(0xFF8E4EC6),
    Color(0xFF0090FF),
)

private fun background(brand: Brand, name: String): Color = when (brand) {
    Brand.NAME_COM -> Color(0xFF282828)
    Brand.CUSTOM -> CustomColors[Math.floorMod(name.hashCode(), CustomColors.size)]
}

fun DrawScope.drawBrand(brand: Brand, name: String, initial: TextLayoutResult?, topLeft: Offset, side: Float) {
    drawRoundRect(background(brand, name), topLeft, Size(side, side), CornerRadius(side * 0.27f))
    when (brand) {
        Brand.NAME_COM -> translate(topLeft.x, topLeft.y) {
            scale(side / NameComUnit, Offset.Zero) {
                drawPath(NameComPath, Color.White)
                drawCircle(Color(0xFF6EDA78), 12.4f, Offset(137.3f, 110.4f))
            }
        }
        Brand.CUSTOM -> if (initial != null) {
            val factor = side * 0.62f / initial.size.height
            withTransform({
                translate(
                    topLeft.x + (side - initial.size.width * factor) / 2f,
                    topLeft.y + (side - initial.size.height * factor) / 2f,
                )
                scale(factor, factor, Offset.Zero)
            }) {
                drawText(initial, Color.White)
            }
        }
    }
}

@Composable
fun BrandIcon(brand: Brand, name: String, side: Dp, modifier: Modifier = Modifier) {
    val initial = if (brand == Brand.CUSTOM) {
        val measurer = rememberTextMeasurer(cacheSize = 0)
        remember(name) { measurer.measure(initialOf(name), InitialStyle) }
    } else {
        null
    }
    Canvas(modifier.size(side)) {
        drawBrand(brand, name, initial, Offset.Zero, size.minDimension)
    }
}

@Composable
fun StackedIcon(subscriptions: List<Subscription>, side: Dp, modifier: Modifier = Modifier) {
    val visible = subscriptions.take(3)
    val tile = side * 0.72f
    val step = (side - tile) / (visible.size - 1).coerceAtLeast(1)
    Box(modifier.size(side)) {
        for (depth in visible.indices.reversed()) {
            val sub = visible[depth]
            Box(
                Modifier
                    .offset(step * depth, side - tile - step * depth)
                    .drawBehind {
                        val rim = 1.1.dp.toPx()
                        drawRoundRect(
                            Color.White,
                            Offset(-rim, -rim),
                            Size(size.width + rim * 2f, size.height + rim * 2f),
                            CornerRadius(size.width * 0.27f + rim),
                        )
                    },
            ) {
                BrandIcon(sub.brand, sub.name, tile)
            }
        }
    }
}

val InitialStyle = textStyle(20.sp, FontWeight.SemiBold)
