package com.wdiscute.utils;

import com.mojang.blaze3d.vertex.VertexConsumer;
//26.1.2 / 26.2: com.mojang.blaze3d.pipeline.RenderPipeline
//26.3: com.mojang.renderpearl.api.pipeline.RenderPipeline + RenderPipelines.GUI
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * Like vanilla's ColoredRectangleRenderState, but with a separate color per corner
 * instead of only a top and bottom color. Submit with
 * {@code GuiGraphicsExtractor#submitGuiElementRenderState}.
 */
public record GradientRectangleRenderState(
        Matrix3x2fc pose,
        int x0, int y0, int x1, int y1,
        int topLeft, int topRight, int bottomRight, int bottomLeft,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements GuiElementRenderState
{
    public GradientRectangleRenderState(
            Matrix3x2fc pose,
            int x0, int y0, int x1, int y1,
            int topLeft, int topRight, int bottomRight, int bottomLeft,
            @Nullable ScreenRectangle scissorArea)
    {
        this(pose, x0, y0, x1, y1, topLeft, topRight, bottomRight, bottomLeft, scissorArea,
                getBounds(x0, y0, x1, y1, pose, scissorArea));
    }

    @Override
    public void buildVertices(VertexConsumer vertexConsumer)
    {
        vertexConsumer.addVertexWith2DPose(pose, x0, y0).setColor(topLeft);
        vertexConsumer.addVertexWith2DPose(pose, x0, y1).setColor(bottomLeft);
        vertexConsumer.addVertexWith2DPose(pose, x1, y1).setColor(bottomRight);
        vertexConsumer.addVertexWith2DPose(pose, x1, y0).setColor(topRight);
    }

    @Override
    public GuiPipeline pipeline()
    {
        return GuiPipeline.DEFAULT;
    }

    @Override
    public TextureSetup textureSetup()
    {
        return TextureSetup.noTexture();
    }

    private static @Nullable ScreenRectangle getBounds(int x0, int y0, int x1, int y1, Matrix3x2fc pose, @Nullable ScreenRectangle scissorArea)
    {
        ScreenRectangle bounds = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
        return scissorArea != null ? scissorArea.intersection(bounds) : bounds;
    }
}
