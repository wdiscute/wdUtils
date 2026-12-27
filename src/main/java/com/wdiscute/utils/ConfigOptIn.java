package com.wdiscute.utils;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ConfigOptIn
{
    public static final Set<ForgeConfigSpec.ConfigValue<?>> SLIDER = ConcurrentHashMap.newKeySet();
    public static final Map<ForgeConfigSpec.ConfigValue<?>, Double> STEP = new ConcurrentHashMap<>();
    public static final Map<ForgeConfigSpec.ConfigValue<?>, String> UNIT = new ConcurrentHashMap<>();
    public static final Map<ForgeConfigSpec.ConfigValue<?>, ForgeConfigSpec.ConfigValue<Boolean>> REQUIRES = new ConcurrentHashMap<>();
    public static final Set<ForgeConfigSpec.ConfigValue<?>> COLLAPSED = ConcurrentHashMap.newKeySet();

    //slider, even with a big range
    public static <T extends ForgeConfigSpec.ConfigValue<?>> T slider(T value)
    {
        SLIDER.add(value);
        return value;
    }

    //slider snaps to multiples of the step
    public static <T extends ForgeConfigSpec.ConfigValue<?>> T step(T value, double step)
    {
        STEP.put(value, step);
        return value;
    }

    //short text after a number like % or ticks, can be a lang key
    public static <T extends ForgeConfigSpec.ConfigValue<?>> T unit(T value, String unit)
    {
        UNIT.put(value, unit);
        return value;
    }

    //greyed out while the other option is off, both in the same config
    public static <T extends ForgeConfigSpec.ConfigValue<?>> T requires(T value, ForgeConfigSpec.ConfigValue<Boolean> other)
    {
        REQUIRES.put(value, other);
        return value;
    }

    //the section this option is in starts collapsed
    public static <T extends ForgeConfigSpec.ConfigValue<?>> T collapsed(T value)
    {
        COLLAPSED.add(value);
        return value;
    }
}
