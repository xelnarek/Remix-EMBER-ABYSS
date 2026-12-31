// Unity 6 / URP 17 Reference Template — EMBER ABYSS
// Place in: Assets/Scripts/Rendering/EmberQualityPreset.cs
using UnityEngine;
using UnityEngine.Rendering.Universal;

namespace EmberAbyss.Rendering
{
    public enum EmberTier
    {
        PcHigh,
        PcUltra4K,
        AndroidMediumGles3,
        AndroidHighVulkan,
        AndroidUltraFlagship
    }

    public enum EmberAntiAliasingMode
    {
        None,
        FXAA,
        SMAA_Low,
        SMAA_Medium,
        TAA_WithSharpen,
        STP_WithTaaFallback
    }

    [CreateAssetMenu(menuName = "EMBER ABYSS/Quality Preset", fileName = "EmberQualityPreset")]
    public sealed class EmberQualityPreset : ScriptableObject
    {
        [Header("Identity")]
        public EmberTier tier = EmberTier.PcUltra4K;
        public string displayName = "PC Ultra (4K HDR10)";
        public UniversalRenderPipelineAsset pipelineAsset;

        [Header("Rendering Path & Resolution")]
        public bool preferForwardPlus = true;
        [Range(0.65f, 1.0f)] public float defaultRenderScale = 1.0f;
        [Range(0.65f, 1.0f)] public float minDynamicRenderScale = 1.0f;
        public EmberAntiAliasingMode antiAliasing = EmberAntiAliasingMode.TAA_WithSharpen;
        public bool enableHdr10Output = true;
        public HDRColorBufferPrecision hdrPrecision = HDRColorBufferPrecision._64Bits;

        [Header("Shadows (fitted to expanded 42-unit arena)")]
        public int mainLightShadowResolution = 4096;
        [Range(1, 4)] public int shadowCascadeCount = 4;
        [Range(18f, 120f)] public float shadowDistance = 90f;
        public bool softShadows = true;

        [Header("Lighting & Micro-Detail")]
        [Range(0, 8)] public int maxAdditionalLightsPerObject = 8; // Ignored when Forward+ is active
        public bool enableSsao = true;
        [Range(1, 6)] public int floorParallaxSteps = 6;
        public int targetAnisotropy = 16;

        [Header("Post-Processing & VFX")]
        public bool enableBloom = true;
        [Range(2, 6)] public int bloomIterations = 6;
        public bool useVfxGraph = true; // False -> GPU instanced Particle System fallback (Android/GLES3)
        public bool useDBufferDecals = true; // False -> Screen-space / mesh decal ring buffer

        [Header("Frame Pacing & Thermal Target")]
        [Tooltip("0 = unlocked / display refresh rate")]
        public int targetFrameRate = 0;
        public bool enableThermalScaler = false;
        [Range(60, 120)] public int thermalTargetFps = 120;
    }
}
