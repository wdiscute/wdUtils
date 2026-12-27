package com.wdiscute.utils;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ConfigOptIn
{
    public static final Set<ModConfigSpec.ConfigValue<?>> SLIDER = ConcurrentHashMap.newKeySet();
    public static final Map<ModConfigSpec.ConfigValue<?>, Double> STEP = new ConcurrentHashMap<>();
    public static final Map<ModConfigSpec.ConfigValue<?>, String> UNIT = new ConcurrentHashMap<>();
    public static final Map<ModConfigSpec.ConfigValue<?>, ModConfigSpec.ConfigValue<Boolean>> REQUIRES = new ConcurrentHashMap<>();
    public static final Set<ModConfigSpec.ConfigValue<?>> COLLAPSED = ConcurrentHashMap.newKeySet();

    //slider, even with a big range
    public static <T extends ModConfigSpec.ConfigValue<?>> T slider(T value)
    {
        SLIDER.add(value);
        return value;
    }

    //slider snaps to multiples of the step
    public static <T extends ModConfigSpec.ConfigValue<?>> T step(T value, double step)
    {
        STEP.put(value, step);
        return value;
    }

    //short text after a number like % or ticks, can be a lang key
    public static <T extends ModConfigSpec.ConfigValue<?>> T unit(T value, String unit)
    {
        UNIT.put(value, unit);
        return value;
    }

    //greyed out while the other option is off, both in the same config
    public static <T extends ModConfigSpec.ConfigValue<?>> T requires(T value, ModConfigSpec.ConfigValue<Boolean> other)
    {
        REQUIRES.put(value, other);
        return value;
    }

    //the section this option is in starts collapsed
    public static <T extends ModConfigSpec.ConfigValue<?>> T collapsed(T value)
    {
        COLLAPSED.add(value);
        return value;
    }
}
