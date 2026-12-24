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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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

private const val Unit24 = 24f

private fun glyph(data: String) = lazy(LazyThreadSafetyMode.NONE) {
    PathParser().parsePathString(data).toPath()
}

private val SpotifyPath by glyph(BrandGlyphs.Spotify)
private val DropboxPath by glyph(BrandGlyphs.Dropbox)
private val NotionPath by glyph(BrandGlyphs.Notion)
private val YouTubePath by glyph(BrandGlyphs.YouTube)
private val ICloudPath by glyph(BrandGlyphs.ICloud)
private val ChatGptPath by glyph(BrandGlyphs.ChatGpt)

private val NetflixDiagonal = Path().apply {
    moveTo(5.4f, 0f)
    lineTo(10.1f, 0f)
    lineTo(18.6f, 24f)
    lineTo(13.9f, 24f)
    close()
}

private val FigmaTopLeft = figmaCell(4f, 0f, roundLeft = true, roundRight = false)
private val FigmaTopRight = figmaCell(12f, 0f, roundLeft = false, roundRight = true)
private val FigmaMidLeft = figmaCell(4f, 8f, roundLeft = true, roundRight = false)
private val FigmaBottomLeft = Path().apply {
    val round = CornerRadius(4f)
    addRoundRect(RoundRect(Rect(4f, 16f, 12f, 24f), round, CornerRadius.Zero, round, round))
}

private fun figmaCell(left: Float, top: Float, roundLeft: Boolean, roundRight: Boolean) = Path().apply {
    val l = if (roundLeft) CornerRadius(4f) else CornerRadius.Zero
    val r = if (roundRight) CornerRadius(4f) else CornerRadius.Zero
    addRoundRect(RoundRect(Rect(left, top, left + 8f, top + 8f), l, r, r, l))
}

private val OneFlag = Brush.linearGradient(
    listOf(Color(0xFFEA4335), Color(0xFFFBBC04)),
    Offset(6f, 9f),
    Offset(14f, 3f),
)
private val OneStem = Brush.verticalGradient(
    0f to Color(0xFFFBBC04),
    0.35f to Color(0xFF34A853),
    0.7f to Color(0xFF4285F4),
    startY = 2f,
    endY = 22f,
)

private val CustomColors = listOf(
    Color(0xFF5B5BD6),
    Color(0xFFE5484D),
    Color(0xFF12A594),
    Color(0xFFF76B15),
    Color(0xFF8E4EC6),
    Color(0xFF0090FF),
)

private fun background(brand: Brand, name: String): Color = when (brand) {
    Brand.SPOTIFY, Brand.NETFLIX -> Color(0xFF121212)
    Brand.FIGMA -> Color(0xFF1E1E1E)
    Brand.DROPBOX -> Color(0xFF0F62FE)
    Brand.NOTION, Brand.GOOGLE_ONE, Brand.YOUTUBE, Brand.ICLOUD, Brand.CHATGPT -> Color.White
    Brand.CUSTOM -> CustomColors[Math.floorMod(name.hashCode(), CustomColors.size)]
}

fun initialOf(name: String): String = name.trim().take(1).uppercase().ifEmpty { "+" }

fun DrawScope.drawBrand(brand: Brand, name: String, initial: TextLayoutResult?, topLeft: Offset, side: Float) {
    val corner = CornerRadius(side * 0.27f)
    val fill = background(brand, name)
    drawRoundRect(fill, topLeft, Size(side, side), corner)
    if (fill == Color.White) {
        drawRoundRect(Color(0x14000000), topLeft, Size(side, side), corner, style = Stroke(side * 0.025f))
    }
    val inset = when (brand) {
        Brand.SPOTIFY -> 0.12f
        Brand.NOTION -> 0.13f
        Brand.DROPBOX, Brand.YOUTUBE, Brand.ICLOUD -> 0.17f
        else -> 0.2f
    }
    translate(topLeft.x + side * inset, topLeft.y + side * inset) {
        scale(side * (1f - inset * 2f) / Unit24, Offset.Zero) {
            drawGlyph(brand)
        }
    }
    if (brand == Brand.CUSTOM && initial != null) {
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

private fun DrawScope.drawGlyph(brand: Brand) {
    when (brand) {
        Brand.SPOTIFY -> drawPath(SpotifyPath, Color(0xFF1ED760))
        Brand.DROPBOX -> drawPath(DropboxPath, Color.White)
        Brand.NOTION -> drawPath(NotionPath, Color.Black)
        Brand.YOUTUBE -> drawPath(YouTubePath, Color(0xFFFF0033))
        Brand.ICLOUD -> drawPath(ICloudPath, Color(0xFF3693F3))
        Brand.CHATGPT -> drawPath(ChatGptPath, Color.Black)
        Brand.NETFLIX -> {
            drawRect(Color(0xFFB1060F), Offset(5.4f, 0f), Size(4.7f, 24f))
            drawRect(Color(0xFFB1060F), Offset(13.9f, 0f), Size(4.7f, 24f))
            drawPath(NetflixDiagonal, Color(0xFFE50914))
        }
        Brand.FIGMA -> {
            drawPath(FigmaTopLeft, Color(0xFFF24E1E))
            drawPath(FigmaTopRight, Color(0xFFFF7262))
            drawPath(FigmaMidLeft, Color(0xFFA259FF))
            drawCircle(Color(0xFF1ABCFE), 4f, Offset(16f, 12f))
            drawPath(FigmaBottomLeft, Color(0xFF0ACF83))
        }
        Brand.GOOGLE_ONE -> {
            drawLine(OneStem, Offset(14f, 3.5f), Offset(14f, 20.5f), 5f, StrokeCap.Round)
            drawLine(OneFlag, Offset(7.5f, 8f), Offset(14f, 3.5f), 5f, StrokeCap.Round)
        }
        Brand.CUSTOM -> Unit
    }
}

@Composable
fun BrandIcon(brand: Brand, name: String, side: Dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val initial = remember(brand, name) {
        if (brand == Brand.CUSTOM) measurer.measure(initialOf(name), InitialStyle) else null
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
