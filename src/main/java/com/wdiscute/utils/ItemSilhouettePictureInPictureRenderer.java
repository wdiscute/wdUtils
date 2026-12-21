package com.wdiscute.utils;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix3x2f;

public final class ItemSilhouettePictureInPictureRenderer extends PictureInPictureRenderer<ItemSilhouettePictureInPictureRenderer.RenderState>
{
    //gui textured with a flat color fragment shader
    public static RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
            .withLocation(Utils.rl(Utils.MOD_ID, "pipeline/item_silhouette"))
            .withFragmentShader(Utils.rl(Utils.MOD_ID, "core/item_silhouette"))
            .build();

    private final BlitCatcher blitCatcher = new BlitCatcher();

    public ItemSilhouettePictureInPictureRenderer(MultiBufferSource.BufferSource bufferSource)
    {
        super(bufferSource);
    }

    @Override
    protected void renderToTexture(RenderState state, PoseStack poseStack)
    {
        poseStack.scale(1, -1, -1);
        FeatureRenderDispatcher dispatcher = Minecraft.getInstance().gameRenderer.getFeatureRenderDispatcher();
        state.item.submit(poseStack, dispatcher.getSubmitNodeStorage(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        dispatcher.renderAllFeatures();
    }

    @Override
    protected void blitTexture(RenderState state, GuiRenderState guiRenderState)
    {
        //grab the normal blit and add it again with the silhouette pipeline
        super.blitTexture(state, blitCatcher);
        BlitRenderState blit = blitCatcher.blit;

        guiRenderState.addBlitToCurrentLayer(new BlitRenderState(
                PIPELINE, blit.textureSetup(), blit.pose(),
                blit.x0(), blit.y0(), blit.x1(), blit.y1(),
                blit.u0(), blit.u1(), blit.v0(), blit.v1(),
                state.color(),
                blit.scissorArea(), blit.bounds()));
    }

    @Override
    protected float getTranslateY(int height, int guiScale)
    {
        return height / 2F;
    }

    @Override
    protected String getTextureLabel()
    {
        return "item silhouette";
    }

    @Override
    public Class<RenderState> getRenderStateClass()
    {
        return RenderState.class;
    }

    private static class BlitCatcher extends GuiRenderState
    {
        BlitRenderState blit;

        @Override
        public void addBlitToCurrentLayer(BlitRenderState blitState)
        {
            blit = blitState;
        }
    }

    public record RenderState(TrackingItemStackRenderState item, Matrix3x2f pose,
                              int x0, int y0, int x1, int y1, float scale,
                              ScreenRectangle scissorArea, ScreenRectangle bounds, int color) implements PictureInPictureRenderState
    {
    }
}
