package com.wdiscute.utils;

import net.minecraft.client.renderer.RenderPassLayouts;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

@EventBusSubscriber(modid = Utils.MOD_ID, value = Dist.CLIENT)
public class UtilsInternalClientEvents
{
    @SubscribeEvent
    private static void onRegisterPictureInPictureRenderers(RegisterPictureInPictureRenderersEvent event)
    {
        event.register(ItemStackPictureInPictureRenderer.RenderState.class, ItemStackPictureInPictureRenderer::new);
        event.register(ItemSilhouettePictureInPictureRenderer.RenderState.class, ItemSilhouettePictureInPictureRenderer::new);
    }

    @SubscribeEvent
    private static void onRegisterRenderPipelines(RegisterRenderPipelinesEvent event)
    {
        event.registerStaticPipeline(ItemSilhouettePictureInPictureRenderer.PIPELINE.pipeline(), RenderPassLayouts.COLOR_ONLY);
    }

}
