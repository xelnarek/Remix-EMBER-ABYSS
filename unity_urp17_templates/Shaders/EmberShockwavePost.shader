// Unity 6 / URP 17 Reference Template — EMBER ABYSS
// Place in: Assets/Shaders/EmberShockwavePost.shader
Shader "Hidden/EmberAbyss/ShockwavePost"
{
    SubShader
    {
        Tags { "RenderPipeline"="UniversalPipeline" }
        Cull Off ZWrite Off ZTest Always

        Pass
        {
            Name "EmberShockwaveBlit"
            HLSLPROGRAM
            #pragma vertex Vert
            #pragma fragment Frag

            #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Core.hlsl"
            #include "Packages/com.unity.render-pipelines.core/Runtime/Utilities/Blit.hlsl"

            float _Shockwave;
            float _Aberration;
            float _SpeedPulse;
            float _DamageFlash;
            float _GrayscaleAudit;

            half4 Frag(Varyings input) : SV_Target
            {
                float2 uv = input.texcoord;
                float2 center = uv - 0.5;
                float dist = length(center);
                float2 dir = dist > 0.0001 ? center / dist : float2(0.0, 0.0);

                // Radial shockwave refraction on Cathedral Bell / ULT
                float waveOffset = _Shockwave * 0.018 * sin(dist * 26.0 - (1.0 - _Shockwave) * 14.0) * (1.0 - dist);
                float2 warpedUv = saturate(uv + dir * waveOffset);

                // Subtle chromatic aberration (scaled by reduced-shake comfort option)
                float ca = (_Aberration * 0.0065 + _SpeedPulse * 0.0028) * dist;
                float3 col;
                if (ca > 0.0002)
                {
                    col.r = SAMPLE_TEXTURE2D_X(_BlitTexture, sampler_LinearClamp, saturate(warpedUv + dir * ca)).r;
                    col.g = SAMPLE_TEXTURE2D_X(_BlitTexture, sampler_LinearClamp, warpedUv).g;
                    col.b = SAMPLE_TEXTURE2D_X(_BlitTexture, sampler_LinearClamp, saturate(warpedUv - dir * ca)).b;
                }
                else
                {
                    col = SAMPLE_TEXTURE2D_X(_BlitTexture, sampler_LinearClamp, warpedUv).rgb;
                }

                // Speed pulse + crimson damage edge
                col += float3(0.18, 0.14, 0.25) * _SpeedPulse * smoothstep(0.38, 0.85, dist);
                col += float3(0.55, 0.05, 0.07) * _DamageFlash * smoothstep(0.22, 0.88, dist);

                // Silhouette readability audit mode
                if (_GrayscaleAudit > 0.5)
                {
                    float g = dot(col, float3(0.2126, 0.7152, 0.0722));
                    col = float3(g, g, g);
                }
                return half4(col, 1.0);
            }
            ENDHLSL
        }
    }
}
