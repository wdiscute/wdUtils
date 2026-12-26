package com.wdiscute.utils;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

public abstract class ConfigButton
{
    public static final List<ConfigButton> ALL = new ArrayList<>();

    public final ForgeConfigSpec spec;
    public final String section;
    public final String text;

    //shows under the options of a section, nested sections are split with a dot like hud.colors
    //an empty section is the top of the config, text can be a lang key
    public ConfigButton(ForgeConfigSpec spec, String section, String text)
    {
        this.spec = spec;
        this.section = section;
        this.text = text;
        ALL.add(this);
    }

    //screen.getPending() and screen.setPending() have the values being edited
    public abstract void click(ConfigScreen screen);
}
