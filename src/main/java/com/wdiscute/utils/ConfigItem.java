package com.wdiscute.utils;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.HashMap;
import java.util.Map;

public class ConfigItem
{
    public static final Map<ForgeConfigSpec.ConfigValue<?>, ConfigItem> ALL = new HashMap<>();

    public final ForgeConfigSpec.ConfigValue<String> value;

    public ConfigItem(ForgeConfigSpec.ConfigValue<String> value)
    {
        this.value = value;
        ALL.put(value, this);
    }

    //stored as an item id like minecraft:diamond
    public static ConfigItem define(ForgeConfigSpec.Builder builder, String path, String defaultItem)
    {
        return new ConfigItem(builder.define(path, defaultItem, o -> o instanceof String s && ResourceLocation.isValidResourceLocation(s)));
    }

    public MaybeStack get()
    {
        return new MaybeStack(new ResourceLocation(value.get()));
    }
}
