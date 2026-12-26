package com.wdiscute.utils;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.List;

public class ConfigEntryList<T>
{
    public final ModConfigSpec.ConfigValue<List<? extends String>> value;
    public final Registry<T> registry;

    public ConfigEntryList(ModConfigSpec.ConfigValue<List<? extends String>> value, Registry<T> registry)
    {
        this.value = value;
        this.registry = registry;
        ConfigEntry.REGISTRIES.put(value, registry);
    }

    //stored as a list of ids like minecraft:creeper
    public static <T> ConfigEntryList<T> define(ModConfigSpec.Builder builder, String path, List<String> defaultEntries, Registry<T> registry)
    {
        return new ConfigEntryList<>(builder.defineList(path, defaultEntries, () -> "", o -> o instanceof String s && ResourceLocation.tryParse(s) != null), registry);
    }

    //skips entries that aren't registered
    public List<T> get()
    {
        List<T> list = new ArrayList<>();
        for (String s : value.get())
            registry.getOptional(ResourceLocation.parse(s)).ifPresent(list::add);
        return list;
    }
}
