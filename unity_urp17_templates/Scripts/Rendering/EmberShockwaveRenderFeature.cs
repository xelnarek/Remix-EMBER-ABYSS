// Unity 6 / URP 17 Reference Template — EMBER ABYSS
// Place in: Assets/Scripts/Rendering/EmberShockwaveRenderFeature.cs
using UnityEngine;
using UnityEngine.Rendering;
using UnityEngine.Rendering.RenderGraphModule;
using UnityEngine.Rendering.RenderGraphModule.Util;
using UnityEngine.Rendering.Universal;

namespace EmberAbyss.Rendering
{
    /// <summary>
    /// Native URP 17 Render Graph post-process feature for Cathedral Bell / ULT shockwave refraction,
    /// chromatic aberration, dash speed pulse, and optional grayscale silhouette audit.
    /// Completely skipped from the Render Graph when inactive (zero mobile TBDR bandwidth cost!).
    /// </summary>
    public sealed class EmberShockwaveRenderFeature : ScriptableRendererFeature
    {
        [SerializeField] private Material shockwaveMaterial;
        [SerializeField] private RenderPassEvent injectionEvent = RenderPassEvent.BeforeRenderingPostProcessing;

        private EmberShockwavePass _pass;

        public static float ShockwaveStrength { get; set; }
        public static float ChromaticAberration { get; set; }
        public static float SpeedPulse { get; set; }
        public static float DamageFlash { get; set; }
        public static bool GrayscaleAudit { get; set; }

        public override void Create()
        {
            _pass = new EmberShockwavePass(shockwaveMaterial)
            {
                renderPassEvent = injectionEvent
            };
        }

        public override void AddRenderPasses(ScriptableRenderer renderer, ref RenderingData renderingData)
        {
            if (shockwaveMaterial == null)
                return;

            // Zero-cost fast path: skip scheduling pass entirely when no effect is active
            bool anyActive =
                ShockwaveStrength > 0.001f ||
                ChromaticAberration > 0.001f ||
                SpeedPulse > 0.001f ||
                DamageFlash > 0.001f ||
                GrayscaleAudit;

            if (!anyActive || renderingData.cameraData.cameraType != CameraType.Game)
                return;

            renderer.EnqueuePass(_pass);
        }

        private sealed class EmberShockwavePass : ScriptableRenderPass
        {
            private readonly Material _material;
            private static readonly int ShockwaveId = Shader.PropertyToID("_Shockwave");
            private static readonly int AberrationId = Shader.PropertyToID("_Aberration");
            private static readonly int SpeedPulseId = Shader.PropertyToID("_SpeedPulse");
            private static readonly int DamageFlashId = Shader.PropertyToID("_DamageFlash");
            private static readonly int GrayscaleId = Shader.PropertyToID("_GrayscaleAudit");

            public EmberShockwavePass(Material material)
            {
                _material = material;
                requiresIntermediateTexture = true;
            }

            public override void RecordRenderGraph(RenderGraph renderGraph, ContextContainer frameData)
            {
                var resourceData = frameData.Get<UniversalResourceData>();
                if (resourceData.isActiveTargetBackBuffer)
                    return;

                TextureHandle src = resourceData.activeColorTexture;
                TextureDesc desc = renderGraph.GetTextureDesc(src);
                desc.name = "EmberShockwaveTemp";
                desc.clearBuffer = false;
                TextureHandle dst = renderGraph.CreateTexture(desc);

                _material.SetFloat(ShockwaveId, ShockwaveStrength);
                _material.SetFloat(AberrationId, ChromaticAberration);
                _material.SetFloat(SpeedPulseId, SpeedPulse);
                _material.SetFloat(DamageFlashId, DamageFlash);
                _material.SetFloat(GrayscaleId, GrayscaleAudit ? 1f : 0f);

                // Safe URP 17 RenderGraphUtils blit (no GrabPass, no legacy Execute)
                var blitParams = new RenderGraphUtils.BlitMaterialParameters(src, dst, _material, 0);
                renderGraph.AddBlitPass(blitParams, passName: "Ember Bell/ULT Shockwave");

                // Hand new texture forward as the active camera color target
                resourceData.cameraColor = dst;
            }
        }
    }
}
