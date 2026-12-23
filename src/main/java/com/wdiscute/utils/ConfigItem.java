package com.wdiscute.utils;

import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.HashMap;
import java.util.Map;

public class ConfigItem
{
    public static final Map<ModConfigSpec.ConfigValue<?>, ConfigItem> ALL = new HashMap<>();

    public final ModConfigSpec.ConfigValue<String> value;

    public ConfigItem(ModConfigSpec.ConfigValue<String> value)
    {
        this.value = value;
        ALL.put(value, this);
    }

    //stored as an item id like minecraft:diamond
    public static ConfigItem define(ModConfigSpec.Builder builder, String path, String defaultItem)
    {
        return new ConfigItem(builder.define(path, defaultItem, o -> o instanceof String s && Identifier.tryParse(s) != null));
    }

    public MaybeStack get()
    {
        return new MaybeStack(Identifier.parse(value.get()));
    }
}
