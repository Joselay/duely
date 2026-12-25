package app.duely.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.asComposeRenderEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val Segments = 24

private const val CurlSource = """
uniform shader content;
uniform float2 origin;
uniform float2 card;
uniform float camera;
uniform float backLight;
uniform float shadow;
uniform float2 fold;
uniform float2 reach;
uniform float4 leftEdge[25];
uniform float4 rightEdge[25];

half4 main(float2 p) {
    float y = p.y - origin.y;
    if (y < reach.x || y > reach.y) {
        return half4(0.0);
    }
    float centerX = origin.x + card.x * 0.5;
    float side = clamp((p.x - origin.x) / card.x, 0.0, 1.0);
    half4 result = half4(0.0);
    float nearest = -100000.0;
    for (int i = 0; i < 24; i++) {
        float from = mix(leftEdge[i].x, rightEdge[i].x, side);
        float to = mix(leftEdge[i + 1].x, rightEdge[i + 1].x, side);
        if (y >= min(from, to) && y < max(from, to)) {
            float4 a = mix(leftEdge[i], rightEdge[i], side);
            float4 b = mix(leftEdge[i + 1], rightEdge[i + 1], side);
            float4 hit = mix(a, b, (y - from) / (to - from));
            if (hit.y > nearest && (hit.y >= 0.0 || y <= 0.0)) {
                float zoom = camera / (camera - hit.y);
                float x = centerX + (p.x - centerX) / zoom;
                half4 color = content.eval(float2(x, origin.y + hit.z));
                if (color.a > 0.02) {
                    nearest = hit.y;
                    if (hit.w < 0.0) {
                        float light = (0.79 + 0.21 * pow(-hit.w, 0.8)) * backLight;
                        result = half4(half3(light) * color.a, color.a);
                    } else {
                        result = half4(color.rgb * half(0.88 + 0.12 * smoothstep(0.0, 0.7, hit.w)), color.a);
                    }
                }
            }
        }
    }
    if (result.a < 1.0 && shadow > 0.0) {
        float depth = (y - mix(fold.x, fold.y, side)) / (card.y * 0.22);
        if (depth > -0.2 && depth < 1.0) {
            float fade = 1.0 - max(depth, 0.0);
            float shade = shadow * fade * fade * float(content.eval(p).a);
            result.a += half(shade) * (1.0 - result.a);
        }
    }
    return result;
}
"""

private val HingeDegrees = floatArrayOf(
    0f, 0f, 0f, 3.6f, 19.9f, 26.2f, 30.9f, 35f, 39f, 42.1f, 43.7f, 43.7f,
    43.7f, 43.7f, 43.7f, 46.8f, 60.3f, 78f, 145f, 190f, 222f, 250f, 270f,
)

private val TipDegrees = floatArrayOf(
    0f, 56.5f, 86.8f, 109.4f, 112.2f, 123.3f, 137f, 151.2f, 167.4f, 188f, 214.6f, 236.1f,
    241f, 240.9f, 240.9f, 243.4f, 273.3f, 330f, 366f, 344f, 322f, 290f, 270f,
)

private val Tightness = floatArrayOf(
    3f, 3f, 2.95f, 2.84f, 2.74f, 2.71f, 2.66f, 2.64f, 2.62f, 2.58f, 2.43f, 2.09f,
    1.72f, 1.41f, 1.16f, 1.07f, 1.1f, 1f, 1f, 1f, 1f, 1f, 1f,
)

private fun FloatArray.sample(progress: Float): Float {
    val position = progress.coerceIn(0f, 1f) * lastIndex
    val index = min(position.toInt(), lastIndex - 1)
    val t = position - index
    val before = this[max(index - 1, 0)]
    val from = this[index]
    val to = this[index + 1]
    val after = this[min(index + 2, lastIndex)]
    val low = min(from, to)
    val high = max(from, to)
    val curve = 0.5f * (
        2f * from + (to - before) * t +
            (2f * before - 5f * from + 4f * to - after) * t * t +
            (3f * from - before - 3f * to + after) * t * t * t
        )
    return curve.coerceIn(low, high)
}

class PageCurl {
    private val shader by lazy(LazyThreadSafetyMode.NONE) { RuntimeShader(CurlSource) }
    private val left = FloatArray((Segments + 1) * 4)
    private val right = FloatArray((Segments + 1) * 4)
    private var bentProgress = Float.NaN
    private var bentHeight = Float.NaN

    fun effect(progress: Float, originX: Float, originY: Float, width: Float, height: Float) = shader.run {
        bendEdges(progress, height)
        val shadow = 0.13f * smoothstep(0f, 0.12f, progress) * (1f - smoothstep(0.6f, 0.8f, progress))
        val foldLeft = left.lowest()
        val foldRight = right.lowest()
        var top = 0f
        var bottom = 0f
        for (i in 0..Segments) {
            top = min(top, min(left[i * 4], right[i * 4]))
            bottom = max(bottom, max(left[i * 4], right[i * 4]))
        }
        if (shadow > 0f) {
            top = min(top, min(foldLeft, foldRight) - height * ShadowDepth * 0.2f)
            bottom = max(bottom, max(foldLeft, foldRight) + height * ShadowDepth)
        }
        setFloatUniform("origin", originX, originY)
        setFloatUniform("card", width, height)
        setFloatUniform("camera", height * CameraDistance)
        setFloatUniform("backLight", 0.9f + 0.1f * smoothstep(0.42f, 0.62f, progress))
        setFloatUniform("shadow", shadow)
        setFloatUniform("fold", foldLeft, foldRight)
        setFloatUniform("reach", top - 1f, bottom + 1f)
        setFloatUniform("leftEdge", left)
        setFloatUniform("rightEdge", right)
        RenderEffect.createRuntimeShaderEffect(this, "content").asComposeRenderEffect()
    }

    fun outline(progress: Float, height: Float): CurlOutline {
        bendEdges(progress, height)
        return CurlOutline(left.lowest(), right.lowest(), left.highest(), right.highest())
    }

    private fun bendEdges(progress: Float, height: Float) {
        if (progress == bentProgress && height == bentHeight) return
        bentProgress = progress
        bentHeight = height
        val lag = 0.027f * smoothstep(0f, 0.06f, progress) * (1f - smoothstep(0.3f, 0.82f, progress) * 0.55f) *
            (1f - smoothstep(0.7f, 0.84f, progress))
        bend(left, progress - lag, height)
        bend(right, progress + lag, height)
    }

    private fun bend(edge: FloatArray, progress: Float, height: Float) {
        val hinge = HingeDegrees.sample(progress) * Radians
        val tip = TipDegrees.sample(progress) * Radians
        val tightness = Tightness.sample(progress)
        val camera = height * CameraDistance
        val step = (height + Overscan) / Segments
        var y = 0f
        var z = 0f
        for (i in 0..Segments) {
            val angle = hinge + (tip - hinge) * (i.toFloat() / Segments).pow(tightness)
            if (i > 0) {
                val middle = hinge + (tip - hinge) * ((i - 0.5f) / Segments).pow(tightness)
                y += cos(middle) * step
                z += sin(middle) * step
            }
            val slot = i * 4
            edge[slot] = height / 2f + (y - height / 2f) * camera / (camera - z)
            edge[slot + 1] = z
            edge[slot + 2] = step * i
            edge[slot + 3] = cos(angle)
        }
    }

    private fun FloatArray.lowest(): Float {
        var result = 0f
        for (i in 0..Segments) if (this[i * 4 + 1] >= 0f) result = max(result, this[i * 4])
        return result
    }

    private fun FloatArray.highest(): Float {
        var turn = 0
        for (i in 0..Segments) if (this[i * 4] > this[turn * 4]) turn = i
        var result = this[turn * 4]
        for (i in turn..Segments) result = min(result, this[i * 4])
        return result
    }

    companion object {
        const val RingsReturn = 0.8f
        private const val CameraDistance = 9.5f
        private const val Overscan = 3f
        private const val ShadowDepth = 0.22f
        private const val Radians = PI.toFloat() / 180f
    }
}

class CurlOutline(val foldLeft: Float, val foldRight: Float, val topLeft: Float, val topRight: Float)

fun smoothstep(from: Float, to: Float, value: Float): Float {
    val t = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
