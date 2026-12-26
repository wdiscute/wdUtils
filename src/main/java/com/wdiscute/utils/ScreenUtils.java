package com.wdiscute.utils;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wdiscute.utils.compat.EmiCompat;
import com.wdiscute.utils.compat.JeiCompat;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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
            tooltip = new ArrayList<>(){{add(comp);}};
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
            tooltip.add(Math.clamp(index, 0, tooltip.size()), component);
        }

        @SuppressWarnings("unchecked")
        public static void render(GuiGraphicsExtractor guiGraphics, Font font, int x, int y)
        {
            if (stack != null)
                guiGraphics.setTooltipForNextFrame(font, stack, x, y);

            if (tooltip != null)
            {
                if (maxLines > 0 && tooltip.size() > maxLines)
                    applyScroll();

                guiGraphics.setTooltipForNextFrame(font, tooltip, Optional.empty(), x, y);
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
        public static void raw(GuiGraphicsExtractor guiGraphics, Font font, int mouseX, int mouseY, List<Component> components)
        {
            guiGraphics.setTooltipForNextFrame(font, components, Optional.empty(), mouseX, mouseY);
        }

        //stack tooltip
        public static void raw(GuiGraphicsExtractor guiGraphics, Font font, int mouseX, int mouseY, ItemStack stack)
        {
            guiGraphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
        }
    }

    @EventBusSubscriber(modid = Utils.MOD_ID, value = Dist.CLIENT)
    static class TooltipEvents
    {
        @SubscribeEvent
        public static void mouseScrolled(ScreenEvent.MouseScrolled.Pre event)
        {
            if (!Tooltip.isScrolling()) return;

            if (event.getScrollDeltaY() > 0 && Tooltip.scroll > 0)
                Tooltip.scroll--;

            if (event.getScrollDeltaY() < 0 && Tooltip.scroll < Tooltip.maxScroll)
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
        color = (color & 0x00FFFFFF) | ((Math.clamp(alpha, 0, 255) & 0xFF) << 24);
    }

    // 0-1
    public static void setAlphaF(float alpha)
    {
        setAlpha((int)(Math.clamp(alpha, 0, 1) * 255.0f));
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
    public record Image(Identifier id, int textureWidth, int textureHeight)
    {
        public static final Codec<Image> CODEC = RecordCodecBuilder.create(instance ->
                instance.group(
                        Identifier.CODEC.fieldOf("identifier").forGetter(Image::id),
                        Codec.INT.fieldOf("texture_width").forGetter(Image::textureWidth),
                        Codec.INT.fieldOf("texture_height").forGetter(Image::textureHeight)
                ).apply(instance, Image::new));

        public static Codec<Image> codecFixedSize(int textureWidth, int textureHeight)
        {
            return Identifier.CODEC.xmap(
                    id -> new Image(id, textureWidth, textureHeight),
                    Image::id
            );
        }

        public static StreamCodec<ByteBuf, Image> streamCodecFixedSize(int textureWidth, int textureHeight)
        {
            return StreamCodec.composite(
                    Identifier.STREAM_CODEC, Image::id,
                    (o) -> new Image(o, textureWidth, textureHeight));
        }

        public static final StreamCodec<ByteBuf, Image> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Image::id,
                ByteBufCodecs.INT, Image::textureWidth,
                ByteBufCodecs.INT, Image::textureHeight,
                Image::new
        );

        public void render(GuiGraphicsExtractor guiGraphics)
        {
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, id,
                    0, 0,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight,
                    color
            );

            resetColor();
        }

        public void render(GuiGraphicsExtractor guiGraphics, int x, int y)
        {
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, id,
                    x, y,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight,
                    color
            );

            resetColor();
        }

        public void render(GuiGraphicsExtractor guiGraphics, int x, int y, float scale)
        {
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, id,
                    x, y,
                    (int) (textureWidth * scale), (int) (textureHeight * scale),
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight,
                    color
            );

            resetColor();
        }

        //renders the image centered on x, y
        public void renderCentered(GuiGraphicsExtractor guiGraphics, int x, int y)
        {
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, id,
                    x - textureWidth / 2, y - textureHeight / 2,
                    0, 0,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight,
                    textureWidth, textureHeight,
                    color
            );

            resetColor();
        }

        //renders the image centered on the current pose origin
        public void renderCentered(GuiGraphicsExtractor guiGraphics)
        {
            renderCentered(guiGraphics, 0, 0);
        }

        public void render(GuiGraphicsExtractor guiGraphics, int x, int y, float xOffset, float yOffset, int sectionWidth, int sectionHeight)
        {
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, id,
                    x, y,
                    xOffset, yOffset,
                    sectionWidth, sectionHeight,
                    sectionWidth, sectionHeight,
                    textureWidth, textureHeight,
                    color
            );

            resetColor();
        }
    }

    public static void image(GuiGraphicsExtractor guiGraphics, Identifier rl, int x, int y, float xOffset, float yOffset, int textureWidth, int textureHeight)
    {
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, rl, x, y, xOffset, yOffset, textureWidth, textureHeight, textureWidth, textureHeight, color);
        resetColor();
    }

    public static void image(GuiGraphicsExtractor guiGraphics, Identifier rl, int x, int y, int textureWidth, int textureHeight)
    {
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, rl, x, y, 0, 0, textureWidth, textureHeight, textureWidth, textureHeight, color);
        resetColor();
    }

    //
    // ,--.   ,--.
    // `--' ,-'  '-.  ,---.  ,--,--,--.
    // ,--. '-.  .-' | .-. : |        |
    // |  |   |  |   \   --. |  |  |  |
    // `--'   `--'    `----' `--`--`--'
    //
    public static void item(GuiGraphicsExtractor guiGraphics, ItemStack itemStack, int x, int y)
    {
        guiGraphics.item(itemStack, x, y);
    }

    public static void item(GuiGraphicsExtractor guiGraphics, ItemStack itemStack, int x, int y, Matrix3x2fStack poseStack, float scale)
    {
        poseStack.pushMatrix();
        poseStack.translate(x - 8, y - 8);
        poseStack.scale(scale, scale);
        guiGraphics.item(itemStack, 0, 0);
        poseStack.popMatrix();
    }

    //item drawn all black
    public static void itemSilhouette(GuiGraphicsExtractor guiGraphics, ItemStack itemStack, int x, int y, float scale)
    {
        itemSilhouette(guiGraphics, itemStack, x, y, scale, 0xff000000);
    }

    //item drawn as a flat argb color
    public static void itemSilhouette(GuiGraphicsExtractor guiGraphics, ItemStack itemStack, int x, int y, float scale, int color)
    {
        if (itemStack.isEmpty()) return;

        TrackingItemStackRenderState renderState = new TrackingItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(renderState, itemStack,
                ItemDisplayContext.GUI, Minecraft.getInstance().level, Minecraft.getInstance().player, 0);

        Matrix3x2f pose = new Matrix3x2f(guiGraphics.pose()).translate(x, y).scale(scale);
        ScreenRectangle scissor = guiGraphics.peekScissorStack();
        ScreenRectangle bounds = new ScreenRectangle(0, 0, 16, 16).transformMaxBounds(pose);
        if (scissor != null)
            bounds = scissor.intersection(bounds);

        guiGraphics.submitPictureInPictureRenderState(new ItemSilhouettePictureInPictureRenderer.RenderState(
                renderState, pose, 0, 0, 16, 16, 16, scissor, bounds, color));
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
        public void render(GuiGraphicsExtractor guiGraphics, Font font)
        {
            guiGraphics.text(font, text, 0, 0, color, shadow);
        }

        public void render(GuiGraphicsExtractor guiGraphics, Font font, int x, int y)
        {
            guiGraphics.text(font, text, x, y, color, shadow);
        }
    }

    public static void text(GuiGraphicsExtractor guiGraphics, Font font, Component text, int x, int y, int color, boolean shadow)
    {
        guiGraphics.text(font, text, x, y, color, shadow);
    }

    public static void text(GuiGraphicsExtractor guiGraphics, Font font, Component text, int x, int y, int color, boolean shadow, int sizeToScissor)
    {
        guiGraphics.enableScissor(x - 10, y - 10, x + sizeToScissor, y + 10);
        guiGraphics.text(font, text, x, y, color, shadow);
        guiGraphics.disableScissor();
    }

    public static void text(GuiGraphicsExtractor guiGraphics, Font font, Component text, int x, int y, int color)
    {
        guiGraphics.text(font, text, x, y, color, true);
    }

    public static void text(GuiGraphicsExtractor guiGraphics, Font font, String text, int x, int y, int color, boolean shadow)
    {
        guiGraphics.text(font, text, x, y, color, shadow);
    }

    public static void text(GuiGraphicsExtractor guiGraphics, Font font, String text, int x, int y, int color)
    {
        guiGraphics.text(font, text, x, y, color, true);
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
    public static void centeredScrollingText(GuiGraphicsExtractor guiGraphics, Font font, String text, int centerX, int minX, int maxX, int y, int color)
    {
        centeredScrollingText(guiGraphics, font, Component.literal(text), centerX, minX, maxX, y, color, false);
    }

    public static void centeredScrollingText(GuiGraphicsExtractor guiGraphics, Font font, Component text, int centerX, int minX, int maxX, int y, int color)
    {
        centeredScrollingText(guiGraphics, font, text, centerX, minX, maxX, y, color, false);
    }

    public static void centeredScrollingText(GuiGraphicsExtractor guiGraphics, Font font, String text, int centerX, int minX, int maxX, int y, int color, boolean shadow)
    {
        centeredScrollingText(guiGraphics, font, Component.literal(text), centerX, minX, maxX, y, color, shadow);
    }

    public static void centeredScrollingText(GuiGraphicsExtractor guiGraphics, Font font, Component text, int centerX, int minX, int maxX, int y, int color, boolean shadow)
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
            guiGraphics.text(font, text, x, y, color, shadow);
            guiGraphics.disableScissor();
        }
        else
        {
            int i1 = Mth.clamp(centerX, minX + i / 2, maxX - i / 2);
            guiGraphics.text(font, text.getVisualOrderText(), i1 - font.width(text.getVisualOrderText()) / 2, y, color, shadow);
        }
    }

    public static void scrollingText(GuiGraphicsExtractor guiGraphics, Font font, Component text, int minX, int maxX, int y, int color, boolean shadow)
    {
        scrollingText(guiGraphics, font, text, minX, maxX, y, color, shadow, 300);
    }

    public static void scrollingText(GuiGraphicsExtractor guiGraphics, Font font, Component text, int minX, int maxX, int y, int color, boolean shadow, int scrollingSpeed)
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
            guiGraphics.text(font, text, x, y, color, shadow);
            guiGraphics.disableScissor();
        }
        else
        {
            int i1 = Mth.clamp(minX, minX + i / 2, maxX - i / 2);
            guiGraphics.text(font, text.getVisualOrderText(), i1 - font.width(text.getVisualOrderText()) / 2, y, color, shadow);
        }
    }

    public static void centeredText(GuiGraphicsExtractor guiGraphics, Font font, Component text, int x, int y, int color, boolean shadow)
    {
        FormattedCharSequence formattedcharsequence = text.getVisualOrderText();
        guiGraphics.text(font, formattedcharsequence, x - font.width(formattedcharsequence) / 2, y, color, shadow);
    }

    public static void centeredText(GuiGraphicsExtractor guiGraphics, Font font, String text, int x, int y, int color, boolean shadow)
    {
        FormattedCharSequence formattedcharsequence = Component.literal(text).getVisualOrderText();
        guiGraphics.text(font, formattedcharsequence, x - font.width(formattedcharsequence) / 2, y, color, shadow);
    }

    public static void outline(GuiGraphicsExtractor guiGraphics, int x, int y, int sizeX, int sizeY, int color)
    {
        guiGraphics.outline(x, y, sizeX, sizeY, color);
    }

    public static void fill(GuiGraphicsExtractor guiGraphics, int x, int y, int sizeX, int sizeY, int color)
    {
        guiGraphics.fill(x, y, x + sizeX, y + sizeY, color);
    }

    public static void fillGradient(GuiGraphicsExtractor guiGraphics,
                                    int x, int y, int sizeX, int sizeY,
                                    int topLeft, int topRight,
                                    int bottomRight, int bottomLeft)
    {
        if (sizeX <= 0 || sizeY <= 0) return;

        guiGraphics.submitGuiElementRenderState(new GradientRectangleRenderState(
                new Matrix3x2f(guiGraphics.pose()),
                x, y, x + sizeX, y + sizeY,
                topLeft, topRight, bottomRight, bottomLeft,
                guiGraphics.peekScissorStack()
        ));
    }

    //diagonal gradient from the top left corner to the bottom right corner
    public static void fillGradient(GuiGraphicsExtractor guiGraphics,
                                    int x, int y, int sizeX, int sizeY,
                                    int topLeft, int bottomRight)
    {
        int mid = mixArgb(topLeft, bottomRight);
        fillGradient(guiGraphics, x, y, sizeX, sizeY, topLeft, mid, bottomRight, mid);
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

    public static int lerpArgb(float t, int from, int to)
    {
        t = Math.clamp(t, 0f, 1f);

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

    public static void displayRecipe(ItemStack stack)
    {
        if (ModList.get().isLoaded("emi"))
            EmiCompat.displayRecipes(stack);
        else if (ModList.get().isLoaded("jei"))
            JeiCompat.displayRecipes(stack);
    }

    public static void renderItem(GuiGraphicsExtractor guiGraphics, ItemStack stack, float rotY, float rotX, float rotZ, int xOffset, int yOffset, float scale)
    {
        LocalPlayer player = Minecraft.getInstance().player;
        if(player == null) return;

        TrackingItemStackRenderState renderState = new TrackingItemStackRenderState();

        Minecraft.getInstance().getItemModelResolver().updateForTopItem(renderState, stack,
                ItemDisplayContext.FIXED, player.level(), player, 0);

        guiGraphics.submitPictureInPictureRenderState(new ItemStackPictureInPictureRenderer.RenderState(
                renderState, rotY, rotX, rotZ,
                xOffset, yOffset, 16 * scale));
    }

}
