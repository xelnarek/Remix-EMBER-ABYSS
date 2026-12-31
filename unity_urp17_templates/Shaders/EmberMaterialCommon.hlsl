// Unity 6 / URP 17 Reference Template — EMBER ABYSS
// Place in: Assets/Shaders/EmberMaterialCommon.hlsl
// CRITICAL: Include this header in EVERY pass (ForwardLit, ShadowCaster, DepthOnly, DepthNormals)
// so the UnityPerMaterial CBUFFER layout matches byte-for-byte for SRP Batcher compatibility!
#ifndef EMBER_MATERIAL_COMMON_INCLUDED
#define EMBER_MATERIAL_COMMON_INCLUDED

#include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Core.hlsl"

// Global frame uniforms (updated once per frame via Shader.SetGlobal*, NEVER breaks SRP Batcher)
CBUFFER_START(EmberFrameGlobals)
    int _EmberParallaxSteps;
    float _EmberAtmosphereArc; // 0 = cold basalt, 0.5 = copper ember, 1 = blood eclipse
    float4 _EmberFogColor;
    float4 _EmberRipples[4];      // xy = world pos, z = radius, w = strength
    float4 _EmberRippleColors[4]; // rgb = HDR color
    float4 _EmberDecals[16];      // xy = world pos, z = radius, w = alpha
    float _EmberDecalKinds[16];   // 0 scorch, 1 elite ring, 2 ult seal
CBUFFER_END

// Shared per-material CBUFFER for Enemy PBR (identical across ALL passes!)
#define EMBER_ENEMY_CBUFFER \
CBUFFER_START(UnityPerMaterial) \
    float4 _BaseColor; \
    float4 _RimColor; \
    float4 _DetailNormal_ST; \
    float _RimPower; \
    float _RimStrength; \
    float _HpRatio; \
    float _HitFlash; \
    float _Dissolve; \
    float _Telegraph; \
    float _PulsePhase; \
    float _StatusMask; \
    float _Smoothness; \
CBUFFER_END

// Shared per-material CBUFFER for Abyss Floor (identical across ALL passes!)
#define EMBER_FLOOR_CBUFFER \
CBUFFER_START(UnityPerMaterial) \
    float4 _BaseMap_ST; \
    float4 _DetailNormal_ST; \
    float4 _EdgeColorCold; \
    float4 _EdgeColorHot; \
    float _ParallaxScale; \
    float _DetailStrength; \
    float _ArenaRadius; \
    float _EmberCrackIntensity; \
    float _WetnessBoost; \
CBUFFER_END

#endif
