package app.duely.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.asComposeRenderEffect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val Segments = 32

private const val CurlSource = """
uniform shader content;
uniform float2 origin;
uniform float2 card;
uniform float camera;
uniform float opacity;
uniform float4 profile[33];

half4 main(float2 p) {
    float y = p.y - origin.y;
    float centerX = origin.x + card.x * 0.5;
    half4 result = half4(0.0);
    for (int i = 0; i < 32; i++) {
        float4 a = profile[i];
        float4 b = profile[i + 1];
        float low = min(a.x, b.x);
        float high = max(a.x, b.x);
        if (y >= low && y < high) {
            float t = (y - a.x) / (b.x - a.x);
            float4 hit = mix(a, b, t);
            float zoom = camera / (camera - hit.y);
            float x = centerX + (p.x - centerX) / zoom;
            half4 color = content.eval(float2(x, origin.y + hit.z));
            float facing = hit.w;
            if (facing < 0.0) {
                float grain = 0.90 + 0.08 * -facing;
                color = half4(half3(grain) * color.a, color.a);
            } else {
                color.rgb *= half(0.84 + 0.16 * facing);
            }
            result += color * (1.0 - result.a);
            if (result.a > 0.99) {
                break;
            }
        }
    }
    return result * half(opacity);
}
"""

class PageCurl {
    private val shader = RuntimeShader(CurlSource)
    private val profile = FloatArray((Segments + 1) * 4)

    fun effect(progress: Float, left: Float, top: Float, width: Float, height: Float) =
        shader.run {
            bend(progress, height)
            setFloatUniform("origin", left, top)
            setFloatUniform("card", width, height)
            setFloatUniform("camera", height * CameraDistance)
            setFloatUniform("opacity", 1f - smoothstep(0.46f, 0.84f, progress))
            setFloatUniform("profile", profile)
            RenderEffect.createRuntimeShaderEffect(this, "content").asComposeRenderEffect()
        }

    private fun bend(progress: Float, height: Float) {
        val hinge = PI.toFloat() * smoothstep(0.12f, 1.05f, progress)
        val tip = PI.toFloat() * smoothstep(-0.12f, 0.88f, progress) * smoothstep(0f, 0.12f, progress)
        val camera = height * CameraDistance
        val overscan = 3f
        val step = (height + overscan) / Segments
        var y = 0f
        var z = 0f
        for (i in 0..Segments) {
            val angle = hinge + (tip - hinge) * i / Segments
            if (i > 0) {
                val middle = angle - (tip - hinge) / Segments / 2f
                y += cos(middle) * step
                z += sin(middle) * step
            }
            val zoom = camera / (camera - z)
            val slot = (Segments - i) * 4
            profile[slot] = height / 2f + (y - height / 2f) * zoom
            profile[slot + 1] = z
            profile[slot + 2] = step * i
            profile[slot + 3] = cos(angle)
        }
    }

    private companion object {
        const val CameraDistance = 5.5f
    }
}

fun smoothstep(from: Float, to: Float, value: Float): Float {
    val t = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
