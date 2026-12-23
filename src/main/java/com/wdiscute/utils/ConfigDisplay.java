package com.wdiscute.utils;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

public abstract class ConfigDisplay
{
    public static final List<ConfigDisplay> ALL = new ArrayList<>();

    public final ForgeConfigSpec spec;
    public final String section;
    public final int height;

    //shows under the header of a section, nested sections are split with a dot like hud.colors
    public ConfigDisplay(ForgeConfigSpec spec, String section, int height)
    {
        this.spec = spec;
        this.section = section;
        this.height = height;
        ALL.add(this);
    }

    //screen.getPending() has the values being edited
    public abstract void render(GuiGraphics guiGraphics, ConfigScreen screen, int x, int y, int w);
}
