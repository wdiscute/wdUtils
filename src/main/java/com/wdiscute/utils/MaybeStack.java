package com.wdiscute.utils;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.nikdo53.neobackports.io.StreamCodec;
import net.nikdo53.neobackports.io.utils.ByteBufCodecs;
import net.nikdo53.neobackports.registry.DeferredBlock;
import net.nikdo53.neobackports.registry.DeferredItem;

public record MaybeStack(ResourceLocation identifier, int count, CompoundTag patch)
{
    public static final MaybeStack EMPTY = new MaybeStack(Items.AIR);

    public MaybeStack(ResourceLocation rl)
    {
        this(rl, 1, new CompoundTag());
    }

    public MaybeStack(ResourceLocation rl, int count)
    {
        this(rl, count, new CompoundTag());
    }

    public MaybeStack(Item item, int count)
    {
        this(BuiltInRegistries.ITEM.getKey(item), count, new CompoundTag());
    }

    //if identifier is registered, sets itemstack as the default instance
    public static MaybeStack of(ResourceLocation rl)
    {
        return BuiltInRegistries.ITEM.getOptional(rl).map(item -> new MaybeStack(item.getDefaultInstance())).orElseGet(() -> new MaybeStack(rl));
    }

    public MaybeStack(String ns, String path)
    {
        this(new ResourceLocation(ns, path));
    }

    public MaybeStack(DeferredItem<Item> item)
    {
        this(BuiltInRegistries.ITEM.getKey(item.get()));
    }

    public MaybeStack(DeferredBlock<Block> block)
    {
        this(BuiltInRegistries.ITEM.getKey(block.asItem()));
    }

    public MaybeStack(ItemStack stack)
    {
        this(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), stack.serializeNBT());
    }

    public MaybeStack(Item item)
    {
        this(BuiltInRegistries.ITEM.getKey(item));
    }

    public boolean isEmpty()
    {
        return toStack().isEmpty();
    }

    public ItemStack toStack()
    {
        Item item = toItem();
        if (item == Items.AIR) return ItemStack.EMPTY;

        ItemStack stack = new ItemStack(item, count);
        if (!patch.isEmpty()) stack.deserializeNBT(patch);
        return stack;
    }

    public Item toItem()
    {
        return BuiltInRegistries.ITEM.getOptional(identifier).orElse(Items.AIR);
    }

    public static final Codec<MaybeStack> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("identifier").forGetter(MaybeStack::identifier),
            Codec.INT.optionalFieldOf("count", 1).forGetter(MaybeStack::count),
            CompoundTag.CODEC.optionalFieldOf("data_components_patch", new CompoundTag()).forGetter(MaybeStack::patch)
    ).apply(instance, MaybeStack::new));

    public static final StreamCodec<MaybeStack> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.RESOURCE_LOCATION, MaybeStack::identifier,
                    ByteBufCodecs.INT, MaybeStack::count,
                    ByteBufCodecs.fromCodec(CompoundTag.CODEC), MaybeStack::patch,
                    MaybeStack::new
            );
}
