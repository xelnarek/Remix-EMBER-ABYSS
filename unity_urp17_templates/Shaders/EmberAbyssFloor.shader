// Unity 6 / URP 17 Reference Template — EMBER ABYSS
// Place in: Assets/Shaders/EmberAbyssFloor.shader
Shader "EmberAbyss/FloorPBR"
{
    Properties
    {
        _BaseMap ("Basalt Albedo", 2D) = "white" {}
        [Normal] _BumpMap ("Basalt Normal + Height(A)", 2D) = "bump" {}
        _MaskMap ("Roughness(R) Crack(G) AO(B)", 2D) = "white" {}
        [Normal] _DetailNormal ("Micro Detail Normal", 2D) = "bump" {}
        _EdgeColorCold ("Threshold Cold/Copper", Color) = (1.25, 0.62, 0.16, 1)
        _EdgeColorHot ("Threshold Eclipse", Color) = (1.65, 0.22, 0.18, 1)
        _ParallaxScale ("Parallax Depth", Range(0.0, 0.08)) = 0.042
        _DetailStrength ("Detail Normal Strength", Range(0.0, 1.0)) = 0.35
        _ArenaRadius ("Arena Threshold Radius", Float) = 24.0
        _EmberCrackIntensity ("Crack Ember Intensity", Range(0.0, 3.0)) = 0.85
        _WetnessBoost ("Wet Specular Boost", Range(0.0, 2.0)) = 1.2
    }

    SubShader
    {
        Tags { "RenderPipeline"="UniversalPipeline" "RenderType"="Opaque" "Queue"="Geometry" }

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
            #pragma multi_compile_fragment _ _SHADOWS_SOFT
            #pragma multi_compile _ _ADDITIONAL_LIGHTS
            #pragma multi_compile_fog

            #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Lighting.hlsl"
            #include "EmberMaterialCommon.hlsl"

            TEXTURE2D(_BaseMap);      SAMPLER(sampler_BaseMap);
            TEXTURE2D(_BumpMap);      SAMPLER(sampler_BumpMap);
            TEXTURE2D(_MaskMap);      SAMPLER(sampler_MaskMap);
            TEXTURE2D(_DetailNormal); SAMPLER(sampler_DetailNormal);

            EMBER_FLOOR_CBUFFER

            struct Attributes
            {
                float4 positionOS : POSITION;
                float3 normalOS   : NORMAL;
                float4 tangentOS  : TANGENT;
                float2 uv         : TEXCOORD0;
            };

            struct Varyings
            {
                float4 positionCS : SV_POSITION;
                float3 positionWS : TEXCOORD0;
                float3 normalWS   : TEXCOORD1;
                float2 uv         : TEXCOORD2;
                float4 shadowCoord: TEXCOORD3;
                float fogFactor   : TEXCOORD4;
            };

            Varyings Vert(Attributes IN)
            {
                Varyings OUT;
                VertexPositionInputs pos = GetVertexPositionInputs(IN.positionOS.xyz);
                OUT.positionCS = pos.positionCS;
                OUT.positionWS = pos.positionWS;
                OUT.normalWS = TransformObjectToWorldNormal(IN.normalOS);
                OUT.uv = TRANSFORM_TEX(IN.uv, _BaseMap);
                OUT.shadowCoord = GetShadowCoord(pos);
                OUT.fogFactor = ComputeFogFactor(pos.positionCS.z);
                return OUT;
            }

            half4 Frag(Varyings IN) : SV_Target
            {
                float3 V = GetWorldSpaceNormalizeViewDir(IN.positionWS);
                float2 uv = IN.positionWS.xz * 0.16;

                // Steep Parallax Occlusion Mapping (scaled by _EmberParallaxSteps preset)
                int steps = clamp(_EmberParallaxSteps, 1, 6);
                if (steps > 1 && IN.normalWS.y > 0.6)
                {
                    float2 pDir = V.xz / max(0.28, V.y);
                    float layerDepth = 1.0 / (float)steps;
                    float curDepth = 0.0;
                    float2 dUv = pDir * _ParallaxScale * layerDepth;
                    float h = 1.0 - SAMPLE_TEXTURE2D(_BumpMap, sampler_BumpMap, uv).a;
                    [loop]
                    for (int i = 0; i < 6; i++)
                    {
                        if (i >= steps || curDepth >= h) break;
                        uv -= dUv;
                        h = 1.0 - SAMPLE_TEXTURE2D(_BumpMap, sampler_BumpMap, uv).a;
                        curDepth += layerDepth;
                    }
                }

                float3 albedo = SAMPLE_TEXTURE2D(_BaseMap, sampler_BaseMap, uv).rgb;
                float3 nBase = SAMPLE_TEXTURE2D(_BumpMap, sampler_BumpMap, uv).rgb * 2.0 - 1.0;
                float3 nDet = SAMPLE_TEXTURE2D(_DetailNormal, sampler_DetailNormal, IN.positionWS.xz * _DetailNormal_ST.xy).rgb * 2.0 - 1.0;
                float3 mask = SAMPLE_TEXTURE2D(_MaskMap, sampler_MaskMap, uv).rgb;

                float roughness = clamp(mask.r, 0.12, 0.95);
                float crackMask = mask.g;
                float ao = lerp(0.45, 1.0, mask.b);
                float3 N = normalize(float3(nBase.x * 0.85 + nDet.x * _DetailStrength, 1.0, nBase.y * 0.85 + nDet.y * _DetailStrength));

                // Main directional light + tight 24u shadows
                Light mainLight = GetMainLight(IN.shadowCoord);
                float3 H = normalize(mainLight.direction + V);
                float ndl = saturate(dot(N, mainLight.direction));
                float ndv = saturate(dot(N, V));
                float specPow = lerp(96.0, 14.0, roughness * roughness);
                float spec = pow(saturate(dot(N, H)), specPow) * lerp(_WetnessBoost, 0.15, roughness);
                float fresnel = pow(1.0 - ndv, 4.0);

                float3 envSky = lerp(float3(0.08, 0.11, 0.18), float3(0.24, 0.07, 0.06), _EmberAtmosphereArc);
                float3 col = albedo * (0.28 + envSky * 1.4) * ao
                           + albedo * mainLight.color * ndl * mainLight.shadowAttenuation * 1.3
                           + mainLight.color * spec * mainLight.shadowAttenuation
                           + envSky * fresnel * lerp(0.85, 0.18, roughness);

                // Additional dynamic lights (Forward+ cluster on PC / per-object Forward on Android)
                #if defined(_ADDITIONAL_LIGHTS)
                uint pixelLightCount = GetAdditionalLightsCount();
                InputData inputData = (InputData)0;
                inputData.positionWS = IN.positionWS;
                inputData.normalizedScreenSpaceUV = GetNormalizedScreenSpaceUV(IN.positionCS);
                LIGHT_LOOP_BEGIN(pixelLightCount)
                    Light addLight = GetAdditionalLight(lightIndex, IN.positionWS);
                    float aNdl = saturate(dot(N, addLight.direction));
                    col += albedo * addLight.color * (aNdl * addLight.distanceAttenuation * addLight.shadowAttenuation);
                LIGHT_LOOP_END
                #endif

                // Molten ember cracks inside parallax depth
                float pulse = 0.55 + 0.45 * sin(_Time.y * 1.8 + IN.positionWS.x * 0.25 + IN.positionWS.z * 0.22);
                col += float3(1.15, 0.42, 0.12) * crackMask * pulse * (_EmberCrackIntensity * (0.14 + _EmberAtmosphereArc * 0.35));

                // Diegetic 24-unit ritual platform threshold
                float rDist = length(IN.positionWS.xz);
                float edgeGlow = smoothstep(_ArenaRadius - 1.3, _ArenaRadius - 0.15, rDist) *
                                 (1.0 - smoothstep(_ArenaRadius + 0.25, _ArenaRadius + 1.0, rDist));
                col += lerp(_EdgeColorCold.rgb, _EdgeColorHot.rgb, _EmberAtmosphereArc) * edgeGlow;

                // Reactive Bell / ULT floor ripples
                [unroll]
                for (int r = 0; r < 4; r++)
                {
                    float str = _EmberRipples[r].w;
                    if (str > 0.01)
                    {
                        float rd = length(IN.positionWS.xz - _EmberRipples[r].xy);
                        float band = exp(-pow((rd - _EmberRipples[r].z) * 0.85, 2.0));
                        col += _EmberRippleColors[r].rgb * band * str * 1.8;
                    }
                }

                // Organic Fog of War
                col = lerp(col, _EmberFogColor.rgb, saturate(ComputeFogIntensity(IN.fogFactor)));
                return half4(col, 1.0);
            }
            ENDHLSL
        }

        // DepthOnly pass keeps exact same UnityPerMaterial layout for SRP Batcher!
        Pass
        {
            Name "DepthOnly"
            Tags { "LightMode"="DepthOnly" }
            ZWrite On ColorMask R Cull Back
            HLSLPROGRAM
            #pragma vertex DepthVert
            #pragma fragment DepthFrag
            #include "EmberMaterialCommon.hlsl"
            EMBER_FLOOR_CBUFFER
            struct Attributes { float4 positionOS : POSITION; };
            struct Varyings { float4 positionCS : SV_POSITION; };
            Varyings DepthVert(Attributes IN) { Varyings O; O.positionCS = TransformObjectToHClip(IN.positionOS.xyz); return O; }
            half4 DepthFrag(Varyings IN) : SV_Target { return 0; }
            ENDHLSL
        }
    }
}
