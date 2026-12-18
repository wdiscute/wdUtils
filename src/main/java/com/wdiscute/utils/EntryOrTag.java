package com.wdiscute.utils;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public sealed interface EntryOrTag<T>
{
    default String getTranslation(String prefix)
    {
        if (this instanceof Entry<T>(ResourceKey<T> key))
            return prefix + "." + key.location().toLanguageKey();
        if (this instanceof Tag<T>(TagKey<T> tag))
            return "tag." + tag.location().toLanguageKey();
        return "uuuuhhh something went wrong! Oops...";
    }

    boolean matches(Holder<T> entry, Registry<T> registry);

    //the entry, or every entry in the tag
    default List<Holder<T>> getHolders(Registry<T> registry)
    {
        List<Holder<T>> list = new ArrayList<>();
        if (this instanceof Entry<T>(ResourceKey<T> key))
            registry.getHolder(key).ifPresent(list::add);
        if (this instanceof Tag<T>(TagKey<T> tag))
            registry.getTag(tag).ifPresent(o -> o.forEach(list::add));
        return list;
    }

    record Entry<T>(ResourceKey<T> key) implements EntryOrTag<T>
    {
        @Override
        public boolean matches(Holder<T> entry, Registry<T> registry)
        {
            ResourceKey<T> rk = entry.getKey();

            if (rk == null) return false;

            return rk.equals(key);
        }
    }

    record Tag<T>(TagKey<T> tag) implements EntryOrTag<T>
    {
        @Override
        public boolean matches(Holder<T> entry, Registry<T> registry)
        {
            Optional<HolderSet.Named<T>> set = registry.getTag(tag);

            return set.map(holders -> holders.contains(entry)).orElse(false);
        }
    }

    static <T> Codec<EntryOrTag<T>> codec(ResourceKey<? extends Registry<T>> registryKey)
    {
        return Codec.STRING.comapFlatMap(
                s ->
                {
                    if (s.startsWith("#"))
                    {
                        ResourceLocation loc = ResourceLocation.tryParse(s.substring(1));
                        if (loc == null)
                        {
                            return DataResult.error(() -> "Invalid tag id: " + s);
                        }
                        return DataResult.success(new Tag<>(TagKey.create(registryKey, loc)));
                    }
                    else
                    {
                        ResourceLocation loc = ResourceLocation.tryParse(s);
                        if (loc == null)
                        {
                            return DataResult.error(() -> "Invalid resource id: " + s);
                        }
                        return DataResult.success(new Entry<>(ResourceKey.create(registryKey, loc)));
                    }
                },
                entryOrTag -> switch (entryOrTag)
                {
                    case Entry<T> e -> e.key().location().toString();
                    case Tag<T> t -> "#" + t.tag().location();
                }
        );
    }

    //an id, a #tag, or a list of them, single entries are written without the list
    static <T> Codec<List<EntryOrTag<T>>> listCodec(ResourceKey<? extends Registry<T>> registryKey)
    {
        Codec<EntryOrTag<T>> codec = codec(registryKey);
        return Codec.either(codec, codec.listOf()).xmap(o -> o.map(List::of, l -> l), EntryOrTag::compact);
    }

    private static <T> Either<EntryOrTag<T>, List<EntryOrTag<T>>> compact(List<EntryOrTag<T>> list)
    {
        if (list.size() == 1) return Either.left(list.getFirst());
        return Either.right(list);
    }

    static <T> boolean matchesAny(List<EntryOrTag<T>> entries, Holder<T> entry, Registry<T> registry)
    {
        return entries.stream().anyMatch(o -> o.matches(entry, registry));
    }

    //every entry, with tags expanded
    static <T> List<Holder<T>> getHolders(List<EntryOrTag<T>> entries, Registry<T> registry)
    {
        List<Holder<T>> list = new ArrayList<>();
        for (EntryOrTag<T> entry : entries)
            list.addAll(entry.getHolders(registry));
        return list;
    }
}
