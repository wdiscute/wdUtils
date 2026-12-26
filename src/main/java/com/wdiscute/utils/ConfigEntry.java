package com.wdiscute.utils;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ConfigEntry<T>
{
    public static final Map<ForgeConfigSpec.ConfigValue<?>, Registry<?>> REGISTRIES = new ConcurrentHashMap<>();

    public final ForgeConfigSpec.ConfigValue<String> value;
    public final Registry<T> registry;

    public ConfigEntry(ForgeConfigSpec.ConfigValue<String> value, Registry<T> registry)
    {
        this.value = value;
        this.registry = registry;
        REGISTRIES.put(value, registry);
    }

    //stored as an id like minecraft:creeper
    public static <T> ConfigEntry<T> define(ForgeConfigSpec.Builder builder, String path, String defaultEntry, Registry<T> registry)
    {
        return new ConfigEntry<>(builder.define(path, defaultEntry, o -> o instanceof String s && ResourceLocation.isValidResourceLocation(s)), registry);
    }

    //null if it isn't registered
    public T get()
    {
        return registry.getOptional(new ResourceLocation(value.get())).orElse(null);
    }
}
