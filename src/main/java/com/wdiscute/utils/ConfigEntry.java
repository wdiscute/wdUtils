package com.wdiscute.utils;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ConfigEntry<T>
{
    public static final Map<ModConfigSpec.ConfigValue<?>, Registry<?>> REGISTRIES = new ConcurrentHashMap<>();

    public final ModConfigSpec.ConfigValue<String> value;
    public final Registry<T> registry;

    public ConfigEntry(ModConfigSpec.ConfigValue<String> value, Registry<T> registry)
    {
        this.value = value;
        this.registry = registry;
        REGISTRIES.put(value, registry);
    }

    //stored as an id like minecraft:creeper
    public static <T> ConfigEntry<T> define(ModConfigSpec.Builder builder, String path, String defaultEntry, Registry<T> registry)
    {
        return new ConfigEntry<>(builder.define(path, defaultEntry, o -> o instanceof String s && ResourceLocation.tryParse(s) != null), registry);
    }

    //null if it isn't registered
    public T get()
    {
        return registry.getOptional(ResourceLocation.parse(value.get())).orElse(null);
    }
}
