package com.wdiscute.utils;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ConfigOptOut
{
    public static final Set<ForgeConfigSpec.ConfigValue<?>> NO_SLIDER = ConcurrentHashMap.newKeySet();
    public static final Set<ForgeConfigSpec.ConfigValue<?>> NO_DEFAULT_TOOLTIP = ConcurrentHashMap.newKeySet();
    public static final Set<ForgeConfigSpec.ConfigValue<?>> HIDDEN = ConcurrentHashMap.newKeySet();

    //plain number box, even with a small range
    public static <T extends ForgeConfigSpec.ConfigValue<?>> T slider(T value)
    {
        NO_SLIDER.add(value);
        return value;
    }

    //no default value line in the tooltip
    public static <T extends ForgeConfigSpec.ConfigValue<?>> T defaultTooltip(T value)
    {
        NO_DEFAULT_TOOLTIP.add(value);
        return value;
    }

    //only editable in the config file
    public static <T extends ForgeConfigSpec.ConfigValue<?>> T screen(T value)
    {
        HIDDEN.add(value);
        return value;
    }
}
