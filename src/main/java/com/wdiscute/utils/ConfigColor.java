package com.wdiscute.utils;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ConfigColor
{
    public static final Map<ForgeConfigSpec.ConfigValue<?>, ConfigColor> ALL = new HashMap<>();

    public final ForgeConfigSpec.ConfigValue<String> value;
    public final boolean alpha;

    public ConfigColor(ForgeConfigSpec.ConfigValue<String> value, boolean alpha)
    {
        this.value = value;
        this.alpha = alpha;
        ALL.put(value, this);
    }

    //stored as #RRGGBB, or #AARRGGBB with alpha
    public static ConfigColor define(ForgeConfigSpec.Builder builder, String path, int defaultColor, boolean alpha)
    {
        return new ConfigColor(builder.define(path, toHex(defaultColor, alpha), o -> o instanceof String s && isValid(s, alpha)), alpha);
    }

    //argb
    public int get()
    {
        return parse(value.get());
    }

    public static boolean isValid(String s, boolean alpha)
    {
        String hex = s.startsWith("#") ? s.substring(1) : s;
        if (hex.length() == 8 && !alpha) return false;
        if (hex.length() != 6 && hex.length() != 8) return false;

        for (char c : hex.toCharArray())
            if (Character.digit(c, 16) < 0) return false;
        return true;
    }

    public static int parse(String s)
    {
        String hex = s.startsWith("#") ? s.substring(1) : s;
        int color = (int) Long.parseLong(hex, 16);
        if (hex.length() == 6)
            color |= 0xFF000000;
        return color;
    }

    public static String toHex(int color, boolean alpha)
    {
        if (alpha)
            return String.format(Locale.ROOT, "#%08X", color);
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }
}
