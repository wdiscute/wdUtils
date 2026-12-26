package com.wdiscute.utils;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wdiscute.utils.compat.EmiCompat;
import com.wdiscute.utils.compat.JeiCompat;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.nikdo53.neobackports.io.StreamCodec;
import net.nikdo53.neobackports.io.utils.ByteBufCodecs;
import org.joml.Matrix4f;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public class ScreenUtils
{
    //
    //  ,--.                   ,--.   ,--.   ,--.
    //,-'  '-.  ,---.   ,---.  |  | ,-'  '-. `--'  ,---.   ,---.
    //'-.  .-' | .-. | | .-. | |  | '-.  .-' ,--. | .-. | (  .-'
    //  |  |   ' '-' ' ' '-' ' |  |   |  |   |  | | '-' ' .-'  `)
    //  `--'    `---'   `---'  `--'   `--'   `--' |  |-'  `----'
    //                                            `--'

    public static class Tooltip
    {
        public static List<Component> tooltip = null;
        public static ItemStack stack = null;

        //lines shown at once, 0 shows all of them
        public static int maxLines = 0;

        static int scroll = 0;
        static int maxScroll = 0;
        static List<Component> lastScrollable = List.of();
        static long lastScrollableMS = 0;

        public static void set(ItemStack stack)
        {
            Tooltip.stack = stack;
        }

        public static void set(List<Component> list)
        {
            tooltip = new ArrayList<>(list);
            maxLines = 0;
        }

        //mouse wheel scrolls the lines that don't fit
        public static void setScrollable(List<Component> list, int maxLines)
        {
            tooltip = new ArrayList<>(list);
            Tooltip.maxLines = maxLines;
        }

        public static void set(Component comp)
        {
            tooltip = new ArrayList<>()
            {{
                add(comp);
            }};
            maxLines = 0;
        }

        public static void addTranslatable(String string)
        {
            if (tooltip == null)
                tooltip = new ArrayList<>();
            tooltip.add(Component.translatable(string));
        }

        public static void addLiteral(String string)
        {
            if (tooltip == null)
                tooltip = new ArrayList<>();
            tooltip.add(Component.literal(string));
        }

        public static void add(Component component)
        {
            if (tooltip == null)
                tooltip = new ArrayList<>();
            tooltip.add(component);
        }

        public static void add(int index, Component component)
        {
            if (tooltip == null)
                tooltip = new ArrayList<>();
            tooltip.add(Mth.clamp(index, 0, tooltip.size()), component);
        }

        @SuppressWarnings("unchecked")
        public static void render(GuiGraphics guiGraphics, Font font, int x, int y)
        {
            if (stack != null)
                guiGraphics.renderTooltip(font, stack, x, y);

            if (tooltip != null)
            {
                if (maxLines > 0 && tooltip.size() > maxLines)
                    applyScroll();

                guiGraphics.renderTooltip(font, tooltip, Optional.empty(), x, y);
            }

            tooltip = null;
            stack = null;
            maxLines = 0;
        }

        //leaves only the visible lines in the tooltip
        private static void applyScroll()
        {
            //back to the top on a new list
            if (!isScrolling() || !tooltip.equals(lastScrollable))
                scroll = 0;

            lastScrollable = tooltip;
            lastScrollableMS = System.currentTimeMillis();
            maxScroll = tooltip.size() - maxLines;
            scroll = Math.min(scroll, maxScroll);

            //1-12 of 47
            Component position = Component.translatable("wdutils.tooltip.scroll", scroll + 1, scroll + maxLines, tooltip.size()).withStyle(ChatFormatting.DARK_GRAY);

            tooltip = new ArrayList<>(tooltip.subList(scroll, scroll + maxLines));
            tooltip.add(position);
        }

        //if a scrollable tooltip was just on screen
        static boolean isScrolling()
        {
            return System.currentTimeMillis() - lastScrollableMS < 250;
        }

        //tooltip
        public static void raw(GuiGraphics guiGraphics, Font font, int mouseX, int mouseY, List<Component> components)
        {
            guiGraphics.renderTooltip(font, components, Optional.empty(), mouseX, mouseY);
        }

        //stack tooltip
        public static void raw(GuiGraphics guiGraphics, Font font, int mouseX, int mouseY, ItemStack stack)
        {
            guiGraphics.renderTooltip(font, stack, mouseX, mouseY);
        }
    }

    @Mod.EventBusSubscriber(modid = Utils.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    static class TooltipEvents
    {
        @SubscribeEvent
        public static void mouseScrolled(ScreenEvent.MouseScrolled.Pre event)
        {
            if (!Tooltip.isScrolling()) return;

            if (event.getScrollDelta() > 0 && Tooltip.scroll > 0)
                Tooltip.scroll--;

            if (event.getScrollDelta() < 0 && Tooltip.scroll < Tooltip.maxScroll)
                Tooltip.scroll++;

            event.setCanceled(true);
        }
    }


    //
    //               ,--.
    // ,---.  ,---.  |  |  ,---.  ,--.--.
    //| .--' | .-. | |  | | .-. | |  .--'
    //\ `--. ' '-' ' |  | ' '-' ' |  |
    // `---'  `---'  `--'  `---'  `--'
    //

    public static int color = -1;

    // 0-255
    public static void setAlpha(int alpha)
    {
        color = (color & 0x00FFFFFF) | ((Mth.clamp(alpha, 0, 255) & 0xFF) << 24);
    }

    // 0-1
    public static void setAlphaF(float alpha)
    {
        setAlpha((int)(Mth.clamp(alpha, 0, 1) * 255.0f));
    }

    public static void setColor(int color)
    {
        ScreenUtils.color = color;
    }

    public static void setColorF(float alpha, float red, float green, float blue)
    {
        ScreenUtils.color = Utils.toColorF(red, green, blue, alpha);
    }

    public static void setColorI(int alpha, int red, int green, int blue)
    {
        ScreenUtils.color = Utils.toColorI(red, green, blue, alpha);
    }

    public static void resetColor()
    {
        ScreenUtils.color = -1;
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    private static void setColorInternal()
    {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(
                ((color >> 16) & 0xFF) / 255.0f,
                ((color >> 8) & 0xFF) / 255.0f,
                (color & 0xFF) / 255.0f,
                ((color >> 24) & 0xFF) / 255.0f
        );
    }

    //
    // ,--.
    // `--' ,--,--,--.  ,--,--.  ,---.   ,---.
    // ,--. |        | ' ,-.  | | .-. | | .-. :
    // |  | |  |  |  | \ '-'  | ' '-' ' \   --.
    // `--' `--`--`--'  `--`--' .`-  /   `----'
    //                          `---'
    // just like the famous synth pop album Image by Magdalena Bay
    // feeling disk inserted yet?
    public record Image(ResourceLocation id, int textureWidth, int textureHeight)
    {
        public static final Codec<Image> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        ResourceLocation.CODEC.fieldOf("identifier").forGetter(Image::id),
                        Codec.INT.fieldOf("texture_width").forGetter(Image::textureWidth),
                        Codec.INT.fieldOf("texture_height").forGetter(Image::textureHeight)
                ).apply(instance, Image::new));

        public static Codec<Image> codecFixedSize(int textureWidth, int textureHeight)
        {
            return ResourceLocation.CODEC.xmap(
                    id -> new Image(id, textureWidth, textureHeight),
                    Image::id
            );
        }

        public static StreamCodec<Image> streamCodecFixedSize(int textureWidth, int textureHeight)
        {
            return StreamCodec.composite(
                    ByteBufCodecs.RESOURCE_LOCATION, Image::id,
                    (o) -> new Image(o, textureWidth, textureHeight));
        }

        public static final StreamCodec<Image> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.RESOURCE_LOCATION, Image::id,
                ByteBufCodecs.INT, Image::textureWidth,
                ByteBufCodecs.INT, Image::textureHeight,
                Image::new
        );

        public void render(GuiGraphics guiGraphics)
        {
            if (color != -1) setColorInternal();

            guiGraphics.blit(id,
                    0, 0,
                    textureWidth, textureHeight,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );

            resetColor();
        }

        public void render(GuiGraphics guiGraphics, int x, int y)
        {
            if (color != -1) setColorInternal();

            guiGraphics.blit(id,
                    x, y,
                    textureWidth, textureHeight,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );

            resetColor();
        }

        //renders the image centered on x, y
        public void renderCentered(GuiGraphics guiGraphics, int x, int y)
        {
            if (color != -1) setColorInternal();

            guiGraphics.blit(id,
                    x - textureWidth / 2, y - textureHeight / 2,
                    textureWidth, textureHeight,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );

            resetColor();
        }

        //renders the image centered on the current pose origin
        public void renderCentered(GuiGraphics guiGraphics)
        {
            renderCentered(guiGraphics, 0, 0);
        }

        public void render(GuiGraphics guiGraphics, int x, int y, float scale)
        {
            if (color != -1) setColorInternal();

            guiGraphics.blit(id,
                    x, y,
                    (int) (textureWidth * scale), (int) (textureHeight * scale),
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight
            );

            resetColor();
        }

        public void render(GuiGraphics guiGraphics, int x, int y, float xOffset, float yOffset, int sectionWidth, int sectionHeight)
        {
            if (color != -1) setColorInternal();

            guiGraphics.blit(id,
                    x, y,
                    sectionWidth, sectionHeight,
                    xOffset, yOffset,
                    sectionWidth, sectionHeight,
                    textureWidth, textureHeight
            );

            resetColor();
        }
    }

    public static void image(GuiGraphics guiGraphics, ResourceLocation rl, int x, int y, int xOffset, int yOffset, int textureWidth, int textureHeight)
    {
        if (color != -1) setColorInternal();
        guiGraphics.blit(rl, x, y, xOffset, yOffset, textureWidth, textureHeight, textureWidth, textureHeight);
        resetColor();
    }

    public static void image(GuiGraphics guiGraphics, ResourceLocation rl, int x, int y, int textureWidth, int textureHeight)
    {
        if (color != -1) setColorInternal();
        guiGraphics.blit(rl, x, y, 0, 0, textureWidth, textureHeight, textureWidth, textureHeight);
        resetColor();
    }

    //
    // ,--.   ,--.
    // `--' ,-'  '-.  ,---.  ,--,--,--.
    // ,--. '-.  .-' | .-. : |        |
    // |  |   |  |   \   --. |  |  |  |
    // `--'   `--'    `----' `--`--`--'
    //
    public static void item(GuiGraphics guiGraphics, ItemStack itemStack, int x, int y)
    {
        guiGraphics.renderItem(itemStack, x, y);
    }

    public static void item(GuiGraphics guiGraphics, ItemStack itemStack, int x, int y, PoseStack poseStack, float scale)
    {
        poseStack.pushPose();
        poseStack.translate(x - 8, y - 8, 0);
        poseStack.scale(scale, scale, 1);
        guiGraphics.renderItem(itemStack, 0, 0);
        poseStack.popPose();
    }

    //item drawn all black
    public static void itemSilhouette(GuiGraphics guiGraphics, ItemStack itemStack, int x, int y, float scale)
    {
        guiGraphics.flush();
        RenderSystem.setShaderColor(0, 0, 0, 1);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0);
        guiGraphics.pose().scale(scale, scale, 1);
        guiGraphics.renderItem(itemStack, 0, 0);
        guiGraphics.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    static ShaderInstance silhouetteShader;

    //glint gets written here and thrown away
    static BufferBuilder glintBuffer = new BufferBuilder(256);

    //item render type with the silhouette shader swapped in
    static Function<RenderType, RenderType> silhouetteTypes = Util.memoize(o -> new RenderType(
            "wdutils_item_silhouette", o.format(), o.mode(), o.bufferSize(), o.affectsCrumbling(), false,
            () ->
            {
                o.setupRenderState();
                //blend the color alpha on cutout types too
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShader(() -> silhouetteShader);
            },
            () ->
            {
                o.clearRenderState();
                RenderSystem.disableBlend();
            }) {});

    //item drawn as a flat argb color
    public static void itemSilhouette(GuiGraphics guiGraphics, ItemStack itemStack, int x, int y, float scale, int color)
    {
        if (itemStack.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource bs = guiGraphics.bufferSource();

        //entity render types drawn with the silhouette shader, no glint
        glintBuffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        MultiBufferSource source = o ->
        {
            if (o.format() == DefaultVertexFormat.NEW_ENTITY) return bs.getBuffer(silhouetteTypes.apply(o));
            if (o.format() == DefaultVertexFormat.POSITION_TEX) return glintBuffer;
            return bs.getBuffer(o);
        };

        BakedModel model = mc.getItemRenderer().getModel(itemStack, mc.level, mc.player, 0);
        boolean flat = !model.usesBlockLight();

        guiGraphics.flush();
        RenderSystem.setShaderColor(((color >> 16) & 0xFF) / 255f, ((color >> 8) & 0xFF) / 255f, (color & 0xFF) / 255f, ((color >> 24) & 0xFF) / 255f);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0);
        guiGraphics.pose().scale(scale, scale, 1);
        guiGraphics.pose().translate(8, 8, 150);
        guiGraphics.pose().scale(16, -16, 16);

        if (flat) Lighting.setupForFlatItems();
        mc.getItemRenderer().render(itemStack, ItemDisplayContext.GUI, false, guiGraphics.pose(), source, 15728880, OverlayTexture.NO_OVERLAY, model);
        guiGraphics.flush();
        if (flat) Lighting.setupFor3DItems();
        glintBuffer.end().release();

        guiGraphics.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    @Mod.EventBusSubscriber(modid = Utils.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static class ShaderEvents
    {
        @SubscribeEvent
        public static void registerShaders(RegisterShadersEvent event) throws IOException
        {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Utils.rl(Utils.MOD_ID, "item_silhouette"), DefaultVertexFormat.NEW_ENTITY), o -> silhouetteShader = o);
        }
    }


    //
    //  ,--.                        ,--.
    //,-'  '-.  ,---.  ,--.  ,--. ,-'  '-.
    //'-.  .-' | .-. :  \  `'  /  '-.  .-'
    //  |  |   \   --.  /  /.  \    |  |
    //  `--'    `----' '--'  '--'   `--'
    //

    public record Text(Component text, int color, boolean shadow)
    {
        public void render(GuiGraphics guiGraphics, Font font)
        {
            guiGraphics.drawString(font, text, 0, 0, color, shadow);
        }

        public void render(GuiGraphics guiGraphics, Font font, int x, int y)
        {
            guiGraphics.drawString(font, text, x, y, color, shadow);
        }
    }

    public static void text(GuiGraphics guiGraphics, Font font, Component text, int x, int y, int color, boolean shadow)
    {
        guiGraphics.drawString(font, text, x, y, color, shadow);
    }

    public static void text(GuiGraphics guiGraphics, Font font, Component text, int x, int y, int color, boolean shadow, int sizeToScissor)
    {
        guiGraphics.enableScissor(x - 10, y - 10, x + sizeToScissor, y + 10);
        guiGraphics.drawString(font, text, x, y, color, shadow);
        guiGraphics.disableScissor();
    }

    public static void text(GuiGraphics guiGraphics, Font font, Component text, int x, int y, int color)
    {
        guiGraphics.drawString(font, text, x, y, color, true);
    }

    public static void text(GuiGraphics guiGraphics, Font font, String text, int x, int y, int color, boolean shadow)
    {
        guiGraphics.drawString(font, text, x, y, color, shadow);
    }

    public static void text(GuiGraphics guiGraphics, Font font, String text, int x, int y, int color)
    {
        guiGraphics.drawString(font, text, x, y, color, true);
    }

    //
    //                               ,--. ,--. ,--.
    // ,---.   ,---. ,--.--.  ,---.  |  | |  | `--' ,--,--,   ,---.
    //(  .-'  | .--' |  .--' | .-. | |  | |  | ,--. |      \ | .-. |
    //.-'  `) \ `--. |  |    ' '-' ' |  | |  | |  | |  ||  | ' '-' '
    //`----'   `---' `--'     `---'  `--' `--' `--' `--''--' .`-  /
    //  ,--.                        ,--.                     `---'
    //,-'  '-.  ,---.  ,--.  ,--. ,-'  '-.
    //'-.  .-' | .-. :  \  `'  /  '-.  .-'
    //  |  |   \   --.  /  /.  \    |  |
    //  `--'    `----' '--'  '--'   `--'
    //

    public static void centeredScrollingText(GuiGraphics guiGraphics, Font font, String text, int centerX, int minX, int maxX, int y, int color, boolean shadow)
    {
        centeredScrollingText(guiGraphics, font, Component.literal(text), centerX, minX, maxX, y, color, shadow);
    }

    public static void centeredScrollingText(GuiGraphics guiGraphics, Font font, Component text, int centerX, int minX, int maxX, int y, int color, boolean shadow)
    {
        int i = font.width(text);
        int k = maxX - minX;
        if (i > k)
        {
            int l = i - k;
            double d0 = (double) Util.getMillis() / (double) 300.0F;
            double d1 = Math.max((double) l * (double) 0.5F, 3.0F);
            double d2 = Math.sin((Math.PI / 2D) * Math.cos((Math.PI * 2D) * d0 / d1)) / (double) 2.0F + (double) 0.5F;
            double d3 = Mth.lerp(d2, 0.0F, l);
            guiGraphics.enableScissor(minX, y - 10, maxX, y + 10);
            int x = minX - (int) d3;
            guiGraphics.drawString(font, text, x, y, color, shadow);
            guiGraphics.disableScissor();
        }
        else
        {
            int i1 = Mth.clamp(centerX, minX + i / 2, maxX - i / 2);
            guiGraphics.drawString(font, text.getVisualOrderText(), i1 - font.width(text.getVisualOrderText()) / 2, y, color, shadow);
        }
    }

    public static void centeredScrollingText(GuiGraphics guiGraphics, Font font, String text, int centerX, int minX, int maxX, int y, int color)
    {
        centeredScrollingText(guiGraphics, font, Component.literal(text), centerX, minX, maxX, y, color, false);
    }

    public static void centeredScrollingText(GuiGraphics guiGraphics, Font font, Component text, int centerX, int minX, int maxX, int y, int color)
    {
        centeredScrollingText(guiGraphics, font, text, centerX, minX, maxX, y, color, false);
    }

    public static void scrollingText(GuiGraphics guiGraphics, Font font, Component text, int minX, int maxX, int y, int color, boolean shadow)
    {
        scrollingText(guiGraphics, font, text, minX, maxX, y, color, shadow, 300);
    }

    public static void scrollingText(GuiGraphics guiGraphics, Font font, Component text, int minX, int maxX, int y, int color, boolean shadow, int scrollingSpeed)
    {
        int i = font.width(text);
        int k = maxX - minX;
        if (i > k)
        {
            int l = i - k;
            double d0 = (double) Util.getMillis() / (double) scrollingSpeed;
            double d1 = Math.max((double) l * (double) 0.5F, 3.0F);
            double d2 = Math.sin((Math.PI / 2D) * Math.cos((Math.PI * 2D) * d0 / d1)) / (double) 2.0F + (double) 0.5F;
            double d3 = Mth.lerp(d2, 0.0F, l);
            guiGraphics.enableScissor(minX, y - 20, maxX, y + 20);
            int x = minX - (int) d3;
            guiGraphics.drawString(font, text, x, y, color, shadow);
            guiGraphics.disableScissor();
        }
        else
        {
            int i1 = Mth.clamp(minX, minX + i / 2, maxX - i / 2);
            guiGraphics.drawString(font, text.getVisualOrderText(), i1 - font.width(text.getVisualOrderText()) / 2, y, color, shadow);
        }
    }

    public static void centeredText(GuiGraphics guiGraphics, Font font, Component text, int x, int y, int color, boolean shadow)
    {
        FormattedCharSequence formattedcharsequence = text.getVisualOrderText();
        guiGraphics.drawString(font, formattedcharsequence, x - font.width(formattedcharsequence) / 2, y, color, shadow);
    }

    public static void centeredText(GuiGraphics guiGraphics, Font font, String text, int x, int y, int color, boolean shadow)
    {
        FormattedCharSequence formattedcharsequence = Component.literal(text).getVisualOrderText();
        guiGraphics.drawString(font, formattedcharsequence, x - font.width(formattedcharsequence) / 2, y, color, shadow);
    }

    public static void outline(GuiGraphics guiGraphics, int x, int y, int sizeX, int sizeY, int color)
    {
        guiGraphics.renderOutline(x, y, sizeX, sizeY, color);
    }

    public static void fill(GuiGraphics guiGraphics, int x, int y, int sizeX, int sizeY, int color)
    {
        guiGraphics.fill(x, y, x + sizeX, y + sizeY, color);
    }

    public static void displayRecipe(ItemStack stack)
    {
        if (ModList.get().isLoaded("emi"))
            EmiCompat.displayRecipes(stack);
        else if (ModList.get().isLoaded("jei"))
            JeiCompat.displayRecipes(stack);
    }

    public static void renderItem(GuiGraphics guiGraphics, ItemStack stack, float rotY, float rotX, float rotZ, int xOffset, int yOffset, float scale)
    {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;

        if (player == null || minecraft.level == null)
            return;

        PoseStack poseStack = guiGraphics.pose();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();

        poseStack.pushPose();

        poseStack.translate(
                xOffset + 8.0F,
                yOffset + 8.0F,
                100.0F
        );

        float itemScale = 16.0F * scale;
        poseStack.scale(itemScale, itemScale, itemScale);

        poseStack.mulPose(Axis.YP.rotationDegrees(rotY));
        poseStack.mulPose(Axis.XP.rotationDegrees(rotX));
        poseStack.mulPose(Axis.ZP.rotationDegrees(rotZ));

        minecraft.getItemRenderer().renderStatic(
                stack,
                ItemDisplayContext.FIXED,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                poseStack,
                bufferSource,
                minecraft.level,
                0
        );

        bufferSource.endBatch();

        poseStack.popPose();
    }

    public static void fillGradient(GuiGraphics graphics,
                                    int x1, int y1, int sizeX, int sizeY,
                                    int topLeft, int topRight,
                                    int bottomRight, int bottomLeft)
    {
        int x2 = x1 + sizeX;
        int y2 = y1 + sizeY;
        Matrix4f matrix = graphics.pose().last().pose();

        VertexConsumer buf = graphics.bufferSource().getBuffer(RenderType.gui());
        buf.vertex(matrix, x1, y1, 0).color(topLeft).endVertex();
        buf.vertex(matrix, x1, y2, 0).color(bottomLeft).endVertex();
        buf.vertex(matrix, x2, y2, 0).color(bottomRight).endVertex();
        buf.vertex(matrix, x2, y1, 0).color(topRight).endVertex();
    }

    //i totally wrote this code
    public static int mixArgb(int c1, int c2)
    {
        int a = (((c1 >>> 24) & 0xFF) + ((c2 >>> 24) & 0xFF)) / 2;
        int r = (((c1 >> 16) & 0xFF) + ((c2 >> 16) & 0xFF)) / 2;
        int g = (((c1 >> 8) & 0xFF) + ((c2 >> 8) & 0xFF)) / 2;
        int b = ((c1 & 0xFF) + (c2 & 0xFF)) / 2;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static void fillGradient(GuiGraphics graphics,
                                    int x1, int y1, int sizeX, int sizeY,
                                    int topLeft, int bottomRight)
    {
        int mid = mixArgb(topLeft, bottomRight);
        fillGradient(graphics, x1, y1, sizeX, sizeY, topLeft, mid, bottomRight, mid);
    }

    public static int lerpArgb(float t, int from, int to)
    {
        t = Mth.clamp(t, 0f, 1f);

        int a = lerpChannel(t, from >>> 24, to >>> 24);
        int r = lerpChannel(t, (from >> 16) & 0xFF, (to >> 16) & 0xFF);
        int g = lerpChannel(t, (from >> 8) & 0xFF, (to >> 8) & 0xFF);
        int b = lerpChannel(t, from & 0xFF, to & 0xFF);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int lerpChannel(float t, int a, int b)
    {
        return Math.round(a + (b - a) * t);
    }

    public static int gradient(long time, double speed, int... colors)
    {
        if (colors.length == 0) return 0;
        if (colors.length == 1) return colors[0];

        int n = colors.length;

        double pos = Math.floorMod(time, (long) (speed * n)) / speed;

        int i = (int) pos;
        float t = (float) (pos - i);

        return lerpArgb(t, colors[i], colors[(i + 1) % n]);
    }
}
