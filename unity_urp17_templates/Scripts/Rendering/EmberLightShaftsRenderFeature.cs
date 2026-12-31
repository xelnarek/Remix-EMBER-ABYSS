// Unity 6 / URP 17 Reference Template — EMBER ABYSS
// Place in: Assets/Scripts/Rendering/EmberLightShaftsRenderFeature.cs
using UnityEngine;
using UnityEngine.Rendering;
using UnityEngine.Rendering.RenderGraphModule;
using UnityEngine.Rendering.Universal;

namespace EmberAbyss.Rendering
{
    /// <summary>
    /// Native URP 17 AddRasterRenderPass injecting additive volumetric light shafts in the Cathedral arena.
    /// Draws directly into activeColorTexture with depth testing — zero CopyColor/GrabPass overhead.
    /// </summary>
    public sealed class EmberLightShaftsRenderFeature : ScriptableRendererFeature
    {
        [SerializeField] private RenderPassEvent injectionEvent = RenderPassEvent.BeforeRenderingTransparents;
        [SerializeField] private LayerMask shaftLayerMask;

        private EmberLightShaftsPass _pass;

        public override void Create()
        {
            _pass = new EmberLightShaftsPass(shaftLayerMask)
            {
                renderPassEvent = injectionEvent
            };
        }

        public override void AddRenderPasses(ScriptableRenderer renderer, ref RenderingData renderingData)
        {
            if (renderingData.cameraData.cameraType != CameraType.Game)
                return;
            renderer.EnqueuePass(_pass);
        }

        private sealed class EmberLightShaftsPass : ScriptableRenderPass
        {
            private readonly FilteringSettings _filtering;
            private readonly ShaderTagId _shaderTag = new ShaderTagId("EmberLightShaft");

            private sealed class PassData
            {
                public RendererListHandle rendererList;
            }

            public EmberLightShaftsPass(LayerMask mask)
            {
                _filtering = new FilteringSettings(RenderQueueRange.transparent, mask);
            }

            public override void RecordRenderGraph(RenderGraph renderGraph, ContextContainer frameData)
            {
                var renderingData = frameData.Get<UniversalRenderingData>();
                var cameraData = frameData.Get<UniversalCameraData>();
                var lightData = frameData.Get<UniversalLightData>();
                var resourceData = frameData.Get<UniversalResourceData>();

                using (var builder = renderGraph.AddRasterRenderPass<PassData>("Ember Cathedral Light Shafts", out var passData))
                {
                    var drawSettings = RenderingUtils.CreateDrawingSettings(
                        _shaderTag, renderingData, cameraData, lightData, SortingCriteria.CommonTransparent);
                    var rlParams = new RendererListParams(renderingData.cullResults, drawSettings, _filtering);
                    passData.rendererList = renderGraph.CreateRendererList(rlParams);

                    builder.UseRendererList(passData.rendererList);
                    builder.SetRenderAttachment(resourceData.activeColorTexture, 0, AccessFlags.ReadWrite);
                    builder.SetRenderAttachmentDepth(resourceData.activeDepthTexture, AccessFlags.Read);

                    builder.SetRenderFunc((PassData data, RasterGraphContext ctx) =>
                    {
                        ctx.cmd.DrawRendererList(data.rendererList);
                    });
                }
            }
        }
    }
}
