// Unity 6 / URP 17 Reference Template — EMBER ABYSS
// Place in: Assets/Shaders/EmberEnemyPBR.shader
// NOTE: Avoid MaterialPropertyBlock! Use pooled material instances or StructuredBuffer
// to preserve SRP Batcher compatibility across Squid / Spider / Oracle hordes.
Shader "EmberAbyss/EnemyPBR"
{
    Properties
    {
        _BaseColor ("Base Color", Color) = (0.24, 0.14, 0.28, 1)
        [HDR] _RimColor ("Rim Color (Grayscale-safe contrast)", Color) = (1.15, 0.42, 0.36, 1)
        [Normal] _DetailNormal ("Carapace Micro Detail Normal", 2D) = "bump" {}
        _RimPower ("Rim Power", Range(1.0, 6.0)) = 2.35
        _RimStrength ("Rim Strength", Range(0.0, 3.0)) = 1.45
        _HpRatio ("Diegetic HP Ratio", Range(0.0, 1.0)) = 1.0
        _HitFlash ("Hit Flash", Range(0.0, 1.0)) = 0.0
        _Dissolve ("Ash-Ember Dissolve", Range(0.0, 1.0)) = 0.0
        _Telegraph ("Attack Telegraph Glow", Range(0.0, 1.0)) = 0.0
        _PulsePhase ("Vertex Pulse Phase", Float) = 0.0
        _StatusMask ("Status Flags (1=Pierce,2=Slow,4=Mark,8=Stun)", Float) = 0.0
        _Smoothness ("Carapace Smoothness", Range(0.0, 1.0)) = 0.65
    }

    SubShader
    {
        Tags { "RenderPipeline"="UniversalPipeline" "RenderType"="AlphaTest" "Queue"="AlphaTest" }

        Pass
        {
            Name "ForwardLit"
            Tags { "LightMode"="UniversalForward" }
            Cull Back ZWrite On

            HLSLPROGRAM
            #pragma vertex Vert
            #pragma fragment Frag
            #pragma multi_compile _ _FORWARD_PLUS
            #pragma multi_compile _ _MAIN_LIGHT_SHADOWS _MAIN_LIGHT_SHADOWS_CASCADE
            #pragma multi_compile_fog

            #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Lighting.hlsl"
            #include "EmberMaterialCommon.hlsl"

            TEXTURE2D(_DetailNormal); SAMPLER(sampler_DetailNormal);

            EMBER_ENEMY_CBUFFER

            float Hash3(float3 p)
            {
                p = frac(p * 0.3183099 + 0.1) * 17.0;
                return frac(p.x * p.y * p.z * (p.x + p.y + p.z));
            }

            float Noise3(float3 p)
            {
                float3 i = floor(p);
                float3 f = frac(p);
                f = f * f * (3.0 - 2.0 * f);
                return lerp(
                    lerp(lerp(Hash3(i + float3(0,0,0)), Hash3(i + float3(1,0,0)), f.x),
                         lerp(Hash3(i + float3(0,1,0)), Hash3(i + float3(1,1,0)), f.x), f.y),
                    lerp(lerp(Hash3(i + float3(0,0,1)), Hash3(i + float3(1,0,1)), f.x),
                         lerp(Hash3(i + float3(0,1,1)), Hash3(i + float3(1,1,1)), f.x), f.y),
                    f.z
                );
            }

            struct Attributes
            {
                float4 positionOS : POSITION;
                float3 normalOS   : NORMAL;
                float2 uv         : TEXCOORD0;
            };

            struct Varyings
            {
                float4 positionCS : SV_POSITION;
                float3 positionWS : TEXCOORD0;
                float3 positionOS : TEXCOORD1;
                float3 normalWS   : TEXCOORD2;
                float2 uv         : TEXCOORD3;
            };

            Varyings Vert(Attributes IN)
            {
                Varyings OUT;
                // Organic vertex shader secondary motion (zero CPU cost)
                float breathe = 1.0 + sin(_Time.y * 3.8 + _PulsePhase + IN.positionOS.y * 2.2) * 0.045;
                float charge = 1.0 + _Telegraph * 0.14;
                float3 p = IN.positionOS.xyz * breathe * charge;

                OUT.positionWS = TransformObjectToWorld(p);
                OUT.positionCS = TransformWorldToHClip(OUT.positionWS);
                OUT.positionOS = IN.positionOS.xyz;
                OUT.normalWS = TransformObjectToWorldNormal(IN.normalOS);
                OUT.uv = TRANSFORM_TEX(IN.uv, _DetailNormal);
                return OUT;
            }

            half4 Frag(Varyings IN) : SV_Target
            {
                float dn = Noise3(IN.positionOS * 4.5);
                if (_Dissolve > 0.001)
                    clip(dn - _Dissolve);

                float3 det = SAMPLE_TEXTURE2D(_DetailNormal, sampler_DetailNormal, IN.uv).rgb * 2.0 - 1.0;
                float3 N = normalize(IN.normalWS + det * 0.22);
                float3 V = GetWorldSpaceNormalizeViewDir(IN.positionWS);
                Light light = GetMainLight();

                float ndl = saturate(dot(N, light.direction));
                float ndv = saturate(dot(N, V));
                float3 H = normalize(light.direction + V);
                float spec = pow(saturate(dot(N, H)), lerp(12.0, 64.0, _Smoothness));
                // Strong rim light keeps Squid / Spider / Oracle readable even in grayscale!
                float rim = pow(1.0 - ndv, _RimPower);

                float3 col = _BaseColor.rgb * (0.28 + light.color * ndl)
                           + light.color * spec * 0.45
                           + _RimColor.rgb * rim * _RimStrength;

                // Diegetic HP cracks glowing hotter as enemy nears death
                float dmg = 1.0 - saturate(_HpRatio);
                float crack = smoothstep(0.62 - dmg * 0.32, 0.66 - dmg * 0.32, abs(dn - 0.5) * 2.0);
                col += float3(1.9, 0.45, 0.14) * (1.0 - crack) * dmg * 1.5;

                // Telegraph crimson attack charge pulse
                col += float3(2.1, 0.18, 0.24) * _Telegraph * (0.65 + 0.35 * rim);

                // Status sigil overlays (bitmask encoded)
                int mask = (int)round(_StatusMask);
                if ((mask & 2) != 0) col = lerp(col, float3(0.28, 0.72, 1.25), 0.35 * rim);
                if ((mask & 4) != 0) col += float3(1.4, 1.0, 0.25) * rim * 0.65;
                if ((mask & 8) != 0) col += float3(0.95, 0.45, 1.65) * rim * 0.85;

                // Hit flash + molten dissolve rim
                col += float3(2.2, 2.0, 1.85) * _HitFlash;
                if (_Dissolve > 0.001)
                {
                    float edge = 1.0 - smoothstep(_Dissolve, _Dissolve + 0.16, dn);
                    col += float3(2.4, 0.78, 0.16) * edge * 2.2;
                }
                return half4(col, 1.0);
            }
            ENDHLSL
        }

        // ShadowCaster keeps IDENTICAL UnityPerMaterial layout for SRP Batcher!
        Pass
        {
            Name "ShadowCaster"
            Tags { "LightMode"="ShadowCaster" }
            ZWrite On ZTest LEqual ColorMask 0 Cull Back
            HLSLPROGRAM
            #pragma vertex ShadowVert
            #pragma fragment ShadowFrag
            #include "EmberMaterialCommon.hlsl"
            EMBER_ENEMY_CBUFFER
            struct Attributes { float4 positionOS : POSITION; float3 normalOS : NORMAL; };
            struct Varyings { float4 positionCS : SV_POSITION; };
            Varyings ShadowVert(Attributes IN)
            {
                Varyings O;
                O.positionCS = TransformObjectToHClip(IN.positionOS.xyz);
                return O;
            }
            half4 ShadowFrag(Varyings IN) : SV_Target { return 0; }
            ENDHLSL
        }
    }
}
