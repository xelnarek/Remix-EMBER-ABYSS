// Unity 6 / URP 17 Reference Template — EMBER ABYSS
// Place in: Assets/Scripts/Rendering/EmberGraphicsConfigurator.cs
using System;
using UnityEngine;
using UnityEngine.Rendering;
using UnityEngine.Rendering.Universal;

namespace EmberAbyss.Rendering
{
    /// <summary>
    /// Applies URP 17 presets (Forward+ on PC, Forward on Android), STP/TAA/SMAA upscaling,
    /// HDR10/PQ display output, first-launch hardware auto-detection, and Android 90-120 FPS thermal scaling.
    /// Zero per-frame GC allocations.
    /// </summary>
    public sealed class EmberGraphicsConfigurator : MonoBehaviour
    {
        [SerializeField] private EmberQualityPreset[] presets;
        [SerializeField] private Camera mainCamera;

        private EmberQualityPreset _activePreset;
        private UniversalRenderPipelineAsset _activeAsset;
        private float _currentRenderScale = 1f;
        private float _slowFrameAccum = 0f;
        private float _fastFrameAccum = 0f;

        private static readonly int GlobalAnisoId = Shader.PropertyToID("_EmberParallaxSteps");

        public EmberQualityPreset ActivePreset => _activePreset;
        public bool IsHdr10Active { get; private set; }

        public EmberTier DetectBestTier()
        {
#if UNITY_ANDROID && !UNITY_EDITOR
            bool isVulkan = SystemInfo.graphicsDeviceType == GraphicsDeviceType.Vulkan;
            int ramMb = SystemInfo.systemMemorySize;
            int cores = SystemInfo.processorCount;

            if (isVulkan && ramMb >= 7500 && cores >= 8)
                return EmberTier.AndroidUltraFlagship;
            if (isVulkan && ramMb >= 5000)
                return EmberTier.AndroidHighVulkan;
            return EmberTier.AndroidMediumGles3;
#else
            int vramMb = SystemInfo.graphicsMemorySize;
            int ramMb = SystemInfo.systemMemorySize;
            if (vramMb >= 7000 && ramMb >= 15000)
                return EmberTier.PcUltra4K;
            return EmberTier.PcHigh;
#endif
        }

        private void Awake()
        {
#if !UNITY_ANDROID || UNITY_EDITOR
            ApplyTier(EmberTier.PcUltra4K, autoResolution: false, allowHdr: true);
#else
            ApplyTier(DetectBestTier(), autoResolution: false, allowHdr: true);
#endif
        }

        public void ApplyTier(EmberTier tier, bool autoResolution = false, bool allowHdr = true)
        {
            EmberQualityPreset preset = Array.Find(presets, p => p != null && p.tier == tier);
            if (preset == null)
            {
                Debug.LogError($"[EMBER] Missing EmberQualityPreset for tier: {tier}");
                return;
            }

            _activePreset = preset;
            _activeAsset = preset.pipelineAsset;
            if (_activeAsset != null)
            {
                GraphicsSettings.defaultRenderPipeline = _activeAsset;
                QualitySettings.renderPipeline = _activeAsset;

                // Resolution scale & precision
                _currentRenderScale = autoResolution ? preset.defaultRenderScale : 1.0f;
                _activeAsset.renderScale = _currentRenderScale;
                _activeAsset.hdrColorBufferPrecision = preset.hdrPrecision;

                // Tightly fitted shadows for the 24-unit arena
                _activeAsset.mainLightShadowmapResolution = preset.mainLightShadowResolution;
                _activeAsset.shadowCascadeCount = preset.shadowCascadeCount;
                _activeAsset.shadowDistance = preset.shadowDistance;

                // Additional lights (used on Android Forward; ignored under PC Forward+)
                _activeAsset.maxAdditionalLightsCount = preset.maxAdditionalLightsPerObject;

                // Anti-aliasing / STP upscaling with clean TAA fallback
                ConfigureUpscalingAndAa(_activeAsset, preset.antiAliasing, autoResolution);
            }

            // Global shader parameters (outside UnityPerMaterial — preserves SRP Batcher!)
            Shader.SetGlobalInt(GlobalAnisoId, preset.floorParallaxSteps);
            QualitySettings.anisotropicFiltering = AnisotropicFiltering.ForceEnable;
            Texture.SetGlobalAnisotropicFilteringLimits(preset.targetAnisotropy, preset.targetAnisotropy);

            // Hardware HDR10 (PC) with clean ACES Filmic SDR fallback
            ConfigureHdrOutput(allowHdr && preset.enableHdr10Output);

            // Frame pacing
            Application.targetFrameRate = preset.targetFrameRate;
            QualitySettings.vSyncCount = 0;

            _slowFrameAccum = 0f;
            _fastFrameAccum = 0f;
        }

        private void ConfigureUpscalingAndAa(
            UniversalRenderPipelineAsset asset,
            EmberAntiAliasingMode mode,
            bool autoResolution)
        {
            var camData = mainCamera != null ? mainCamera.GetUniversalAdditionalCameraData() : null;
            switch (mode)
            {
                case EmberAntiAliasingMode.STP_WithTaaFallback:
                    if (autoResolution && SystemInfo.supportsComputeShaders)
                    {
                        asset.upscalingFilter = UpscalingFilterSelection.STP;
                        if (camData != null) camData.antialiasing = AntialiasingMode.TemporalAntiAliasing;
                    }
                    else
                    {
                        asset.upscalingFilter = UpscalingFilterSelection.Linear;
                        if (camData != null)
                        {
                            camData.antialiasing = AntialiasingMode.TemporalAntiAliasing;
                            camData.antialiasingQuality = AntialiasingQuality.High;
                        }
                    }
                    break;

                case EmberAntiAliasingMode.TAA_WithSharpen:
                    asset.upscalingFilter = UpscalingFilterSelection.Linear;
                    if (camData != null)
                    {
                        camData.antialiasing = AntialiasingMode.TemporalAntiAliasing;
                        camData.antialiasingQuality = AntialiasingQuality.High;
                    }
                    break;

                case EmberAntiAliasingMode.SMAA_Medium:
                    asset.upscalingFilter = UpscalingFilterSelection.Linear;
                    if (camData != null)
                    {
                        camData.antialiasing = AntialiasingMode.SubpixelMorphologicalAntiAliasing;
                        camData.antialiasingQuality = AntialiasingQuality.Medium;
                    }
                    break;

                case EmberAntiAliasingMode.SMAA_Low:
                    asset.upscalingFilter = UpscalingFilterSelection.Linear;
                    if (camData != null)
                    {
                        camData.antialiasing = AntialiasingMode.SubpixelMorphologicalAntiAliasing;
                        camData.antialiasingQuality = AntialiasingQuality.Low;
                    }
                    break;

                case EmberAntiAliasingMode.FXAA:
                    asset.upscalingFilter = UpscalingFilterSelection.Linear;
                    if (camData != null)
                        camData.antialiasing = AntialiasingMode.FastApproximateAntialiasing;
                    break;

                default:
                    asset.upscalingFilter = UpscalingFilterSelection.Linear;
                    if (camData != null)
                        camData.antialiasing = AntialiasingMode.None;
                    break;
            }
        }

        private void ConfigureHdrOutput(bool wantHdr10)
        {
            HDROutputSettings hdr = HDROutputSettings.main;
            if (wantHdr10 && hdr != null && hdr.available)
            {
                hdr.RequestHDRModeChange(true);
                hdr.paperWhiteNits = 200f;
                IsHdr10Active = hdr.active;
            }
            else
            {
                if (hdr != null && hdr.active)
                    hdr.RequestHDRModeChange(false);
                IsHdr10Active = false;
            }
        }

        private void Update()
        {
            // Thermal guardrail for Android flagship 90-120 FPS target
            if (_activePreset == null || !_activePreset.enableThermalScaler || _activeAsset == null)
                return;

            float dt = Time.unscaledDeltaTime;
            float targetDt = 1f / _activePreset.thermalTargetFps;

            if (dt > targetDt * 1.18f)
            {
                _slowFrameAccum += dt;
                _fastFrameAccum = 0f;
                if (_slowFrameAccum >= 3.0f && _currentRenderScale > _activePreset.minDynamicRenderScale)
                {
                    _currentRenderScale = Mathf.Max(_activePreset.minDynamicRenderScale, _currentRenderScale - 0.05f);
                    _activeAsset.renderScale = _currentRenderScale;
                    _slowFrameAccum = 0f;
                }
            }
            else if (dt < targetDt * 0.85f)
            {
                _fastFrameAccum += dt;
                _slowFrameAccum = 0f;
                if (_fastFrameAccum >= 6.0f && _currentRenderScale < _activePreset.defaultRenderScale)
                {
                    _currentRenderScale = Mathf.Min(_activePreset.defaultRenderScale, _currentRenderScale + 0.03f);
                    _activeAsset.renderScale = _currentRenderScale;
                    _fastFrameAccum = 0f;
                }
            }
        }
    }
}
