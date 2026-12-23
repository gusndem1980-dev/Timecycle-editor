package com.example.ui.components

import android.graphics.RuntimeShader
import android.graphics.RenderEffect
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.asComposeRenderEffect

@RequiresApi(33)
internal object ModifierPostFxShader {
    private const val SOURCE = """
        uniform shader content;
        uniform float contrast;
        uniform float saturation;
        uniform float exposure;
        uniform float bloom;
        half3 bright(float2 p) {
            half3 c = content.eval(p).rgb;
            return c * smoothstep(0.65, 0.95, dot(c, half3(0.2126, 0.7152, 0.0722)));
        }
        half4 main(float2 p) {
            half4 src = content.eval(p);
            half3 c = src.rgb;
            half gray = dot(c, half3(0.2126, 0.7152, 0.0722));
            c = mix(half3(gray), c, saturation);
            c = (c * exp2(exposure) - 0.5) * contrast + 0.5;
            if (bloom > 0.0) {
                half3 glow = (bright(p+float2(4,0))+bright(p-float2(4,0))
                    +bright(p+float2(0,4))+bright(p-float2(0,4))
                    +bright(p+float2(8,8))+bright(p-float2(8,8))) / 6.0;
                c += glow * bloom * 0.2;
            }
            return half4(clamp(c, 0.0, src.a), src.a);
        }
    """
    fun createShader(): RuntimeShader = RuntimeShader(SOURCE)

    fun effect(contrast: Float, saturation: Float, exposure: Float, bloom: Float, shader: RuntimeShader = createShader()): androidx.compose.ui.graphics.RenderEffect {
        shader.setFloatUniform("contrast", contrast)
        shader.setFloatUniform("saturation", saturation)
        shader.setFloatUniform("exposure", exposure)
        shader.setFloatUniform("bloom", bloom)
        return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
}
