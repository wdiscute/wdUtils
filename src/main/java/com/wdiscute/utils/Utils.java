package com.wdiscute.utils;

import com.google.common.collect.ImmutableMap;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.BaseMapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wdiscute.utils.network.DataEntrySyncPayload;
import com.wdiscute.utils.network.EntitySavedDataSyncPayload;
import com.wdiscute.utils.network.MultiDataEntrySyncPayload;
import com.wdiscute.utils.network.ServerConfigChangePayload;
import com.wdiscute.utils.network.ServerConfigSyncPayload;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.nikdo53.neobackports.event.RegisterPayloadHandlersEvent;
import net.nikdo53.neobackports.io.StreamCodec;
import net.nikdo53.neobackports.io.networking.PacketDistributorNeo;
import net.nikdo53.neobackports.io.networking.PayloadRegistrar;

import java.util.*;
import java.util.function.Consumer;

@Mod(Utils.MOD_ID)
public class Utils
{
    public static final String MOD_ID = "wdutils";

    public static final Random r = new Random();

    //mods with a config screen from registerConfigScreen
    public static final Set<String> CONFIG_SCREEN_MODS = new HashSet<>();

    public Utils()
    {
        //test config, dev only
        if (!FMLEnvironment.production)
        {
            ModLoadingContext context = ModLoadingContext.get();
            context.registerConfig(ModConfig.Type.CLIENT, DevConfig.SPEC_CLIENT);
            context.registerConfig(ModConfig.Type.COMMON, DevConfig.SPEC_COMMON);
            context.registerConfig(ModConfig.Type.SERVER, DevConfig.SPEC_SERVER);
            Utils.registerConfigScreen(0xFF6C8CFF);
        }
    }

    public static ResourceLocation rl(String ns, String path)
    {
        return new ResourceLocation(ns, path);
    }

    public static ResourceLocation rl(String path)
    {
        return new ResourceLocation("minecraft", path);
    }

    public static boolean hasShiftDown()
    {
        return Screen.hasShiftDown();
    }

    @SafeVarargs
    public static <T> boolean containsAny(List<T> list, T... contains)
    {
        for (T s : contains)
            if (list.contains(s)) return true;

        return false;
    }

    @SafeVarargs
    public static <T> boolean containsAll(List<T> list, T... contains)
    {
        for (T s : contains)
            if (!list.contains(s)) return false;
        return true;
    }

    @SafeVarargs
    public static <T> boolean containsNone(List<T> list, T... contains)
    {
        return !containsAny(list, contains);
    }

    public static String calculateRealLifeTimeFromTicks(long ticks)
    {
        long ticksRemainingToCalculate = ticks / 20;
        String finalString = "";

        //days
        if (ticksRemainingToCalculate > 86400)
        {
            finalString += ticksRemainingToCalculate / 86400 + "d ";
            ticksRemainingToCalculate = ticksRemainingToCalculate % 86400;
        }

        //hours
        if (ticksRemainingToCalculate > 3600)
        {
            finalString += ticksRemainingToCalculate / 3600 + "h ";
            ticksRemainingToCalculate = ticksRemainingToCalculate % 3600;
        }

        //minutes
        if (ticksRemainingToCalculate > 60)
        {
            finalString += ticksRemainingToCalculate / 60 + "m ";
            ticksRemainingToCalculate = ticksRemainingToCalculate % 60;
        }

        //seconds
        if (ticksRemainingToCalculate > 0)
        {
            finalString += ticksRemainingToCalculate + "s";
        }
        return finalString;
    }

    public static Holder<EntityType<?>> holderEntity(EntityType<?> entityType)
    {
        return Holder.direct(entityType);
    }

    public static Holder<EntityType<?>> holderEntity(String ns, String path)
    {
        return BuiltInRegistries.ENTITY_TYPE.get(rl(ns, path)).builtInRegistryHolder();
    }

    //returns a smoothed value from min to max, cycling once every `time` seconds
    public static final double TAU = Math.PI * 2.0;

    public static float smooth(float min, float max, float time)
    {
        double angle = System.currentTimeMillis() * (TAU / (time * 1000.0));
        return (float) (min + (Math.sin(angle) + 1.0) * 0.5 * (max - min));
    }

    //0-1
    public static int toColorF(float red, float green, float blue, float alpha)
    {
        int r = Math.round(Mth.clamp(red, 0, 1) * 255);
        int g = Math.round(Mth.clamp(green, 0, 1) * 255);
        int b = Math.round(Mth.clamp(blue, 0, 1) * 255);
        int a = Math.round(Mth.clamp(alpha, 0, 1) * 255);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    //0-1
    public static int toColorI(int red, int green, int blue, int alpha)
    {
        return (Mth.clamp(alpha, 0, 255) << 24) | (Mth.clamp(red, 0, 255) << 16) | (Mth.clamp(green, 0, 255) << 8) | Mth.clamp(blue, 0, 255);
    }

    //0x00ff0000 -> returns 0-255
    public static int intToRed(int packedColor)
    {
        return packedColor >> 16 & 255;
    }

    //0x0000ff00 -> returns 0-255
    public static int intToGreen(int packedColor)
    {
        return packedColor >> 8 & 255;
    }

    //0x000000ff -> returns 0-255
    public static int intToBlue(int packedColor)
    {
        return packedColor & 255;
    }

    public static boolean alwaysTrue(Object... o)
    {
        return true;
    }

    public static boolean alwaysFalse(Object... o)
    {
        return false;
    }

    public static void nothing(Object... o)
    {
    }

    public static <T> void ifNotNull(T o, Consumer<? super T> action)
    {
        if (o != null)
            action.accept(o);
    }

    public static <T> void ifNull(T o, Consumer<? super T> action)
    {
        if (o == null)
            action.accept(null);
    }

    //call from the mod constructor to add a config screen to the mods list, accent is an argb color
    public static void registerConfigScreen(int accent)
    {
        CONFIG_SCREEN_MODS.add(ModLoadingContext.get().getActiveNamespace());
        if (FMLEnvironment.dist.isClient())
            ConfigScreen.register(ModLoadingContext.get(), accent);
    }

    public static boolean i18nExists(String key)
    {
        return Language.getInstance().has(key);
    }

    @SafeVarargs
    public static <T> T orElse(T o, T... orElse)
    {
        if (o != null)
            return o;
        else
            for (T maybeANullValueAsWellWhoKnowsIGuessJavaKnows : orElse)
                if (maybeANullValueAsWellWhoKnowsIGuessJavaKnows != null)
                    return maybeANullValueAsWellWhoKnowsIGuessJavaKnows;
        return null;
    }

    public record Duo<F, S>(F first, S second)
    {
        public static <F, S> Codec<Duo<F, S>> codec(
                Codec<F> firstCodec,
                Codec<S> secondCodec
        )
        {
            return RecordCodecBuilder.create(instance -> instance.group(
                    firstCodec.fieldOf("first").forGetter(Duo::first),
                    secondCodec.fieldOf("second").forGetter(Duo::second)
            ).apply(instance, Duo::new));
        }

        public static <F, S> Codec<Duo<F, S>> codec(
                Codec<F> firstCodec, String firstName,
                Codec<S> secondCodec, String secondName
        )
        {
            return RecordCodecBuilder.create(instance -> instance.group(
                    firstCodec.fieldOf(firstName).forGetter(Duo::first),
                    secondCodec.fieldOf(secondName).forGetter(Duo::second)
            ).apply(instance, Duo::new));
        }

        public static <F, S> StreamCodec<Duo<F, S>> streamCodec(
                StreamCodec<F> firstCodec,
                StreamCodec<S> secondCodec
        )
        {
            return StreamCodec.composite(
                    firstCodec, Duo::first,
                    secondCodec, Duo::second,
                    Duo::new
            );
        }
    }

    public record Trio<F, S, T>(F first, S second, T third)
    {
        public static <F, S, T> Codec<Trio<F, S, T>> codec(
                Codec<F> firstCodec,
                Codec<S> secondCodec,
                Codec<T> thirdCodec
        )
        {
            return RecordCodecBuilder.create(instance -> instance.group(
                    firstCodec.fieldOf("first").forGetter(Trio::first),
                    secondCodec.fieldOf("second").forGetter(Trio::second),
                    thirdCodec.fieldOf("third").forGetter(Trio::third)
            ).apply(instance, Trio::new));
        }

        public static <F, S, T> Codec<Trio<F, S, T>> codec(
                Codec<F> firstCodec, String firstName,
                Codec<S> secondCodec, String secondName,
                Codec<T> thirdCodec, String thirdName
        )
        {
            return RecordCodecBuilder.create(instance -> instance.group(
                    firstCodec.fieldOf(firstName).forGetter(Trio::first),
                    secondCodec.fieldOf(secondName).forGetter(Trio::second),
                    thirdCodec.fieldOf(thirdName).forGetter(Trio::third)
            ).apply(instance, Trio::new));
        }

        public static <F, S, T> StreamCodec<Trio<F, S, T>> streamCodec(
                StreamCodec<F> firstCodec,
                StreamCodec<S> secondCodec,
                StreamCodec<T> thirdCodec
        )
        {
            return StreamCodec.composite(
                    firstCodec, Trio::first,
                    secondCodec, Trio::second,
                    thirdCodec, Trio::third,
                    Trio::new);
        }
    }

    public record Quad<F, S, T, Q>(F first, S second, T third, Q forth)
    {
        public static <F, S, T, Q> Codec<Quad<F, S, T, Q>> codec(
                Codec<F> firstCodec,
                Codec<S> secondCodec,
                Codec<T> thirdCodec,
                Codec<Q> forthCodec
        )
        {
            return RecordCodecBuilder.create(instance -> instance.group(
                    firstCodec.fieldOf("first").forGetter(Quad::first),
                    secondCodec.fieldOf("second").forGetter(Quad::second),
                    thirdCodec.fieldOf("third").forGetter(Quad::third),
                    forthCodec.fieldOf("forth").forGetter(Quad::forth)
            ).apply(instance, Quad::new));
        }

        public static <F, S, T, Q> Codec<Quad<F, S, T, Q>> codec(
                Codec<F> firstCodec, String firstName,
                Codec<S> secondCodec, String secondName,
                Codec<T> thirdCodec, String thirdName,
                Codec<Q> forthCodec, String forthName
        )
        {
            return RecordCodecBuilder.create(instance -> instance.group(
                    firstCodec.fieldOf(firstName).forGetter(Quad::first),
                    secondCodec.fieldOf(secondName).forGetter(Quad::second),
                    thirdCodec.fieldOf(thirdName).forGetter(Quad::third),
                    forthCodec.fieldOf(forthName).forGetter(Quad::forth)
            ).apply(instance, Quad::new));
        }

        public static <F, S, T, Q> StreamCodec<Quad<F, S, T, Q>> streamCodec(
                StreamCodec<F> firstCodec,
                StreamCodec<S> secondCodec,
                StreamCodec<T> thirdCodec,
                StreamCodec<Q> forthCodec
        )
        {
            return StreamCodec.composite(
                    firstCodec, Quad::first,
                    secondCodec, Quad::second,
                    thirdCodec, Quad::third,
                    forthCodec, Quad::forth,
                    Quad::new);
        }
    }

    public static <K, V> StrictUnboundedMapCodec<K, V> strictUnboundedMap(Codec<K> key, Codec<V> value)
    {
        return new StrictUnboundedMapCodec<>(key, value);
    }

    public record StrictUnboundedMapCodec<K, V>(Codec<K> keyCodec,
                                                Codec<V> elementCodec) implements Codec<Map<K, V>>, BaseMapCodec<K, V>
    {
        @Override
        public <T> DataResult<Map<K, V>> decode(DynamicOps<T> ops, MapLike<T> input)
        {
            ImmutableMap.Builder<K, V> builder = ImmutableMap.builder();

            for (Pair<T, T> pair : input.entries().toList())
            {
                DataResult<K> dataresult = this.keyCodec().parse(ops, pair.getFirst());
                DataResult<V> dataresult1 = this.elementCodec().parse(ops, pair.getSecond());
                DataResult<Pair<K, V>> dataresult2 = dataresult.apply2stable(Pair::of, dataresult1);
                var optional = dataresult2.error();
                if (optional.isPresent())
                {
                    String s = optional.get().message();
                    return DataResult.error(() -> dataresult.result().isPresent() ? "Map entry '" + dataresult.result().get() + "' : " + s : s);
                }

                if (!dataresult2.result().isPresent())
                {
                    return DataResult.error(() -> "Empty or invalid map contents are not allowed");
                }

                Pair<K, V> pair1 = dataresult2.result().get();
                builder.put(pair1.getFirst(), pair1.getSecond());
            }

            Map<K, V> map = builder.build();
            return DataResult.success(map);
        }

        @Override
        public <T> DataResult<Pair<Map<K, V>, T>> decode(DynamicOps<T> ops, T input)
        {
            return ops.getMap(input)
                    .setLifecycle(Lifecycle.stable())
                    .flatMap(p_301208_ -> this.decode(ops, (MapLike<T>) p_301208_))
                    .map(p_300941_ -> Pair.of((Map<K, V>) p_300941_, input));
        }

        public <T> DataResult<T> encode(Map<K, V> input, DynamicOps<T> ops, T value)
        {
            return this.encode(input, ops, ops.mapBuilder()).build(value);
        }

        @Override
        public String toString()
        {
            return "StrictUnboundedMapCodec[" + this.keyCodec + " -> " + this.elementCodec + "]";
        }
    }

    @Mod.EventBusSubscriber(modid = Utils.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ModEvents
    {
        @SubscribeEvent
        public static void registerPayloads(final RegisterPayloadHandlersEvent event)
        {
            final PayloadRegistrar registrar = event.registrar("1", Utils.MOD_ID);
            registrar.playToClient(
                    DataEntrySyncPayload.TYPE,
                    DataEntrySyncPayload.STREAM_CODEC,
                    DataEntrySyncPayload::handle
            );

            registrar.playToClient(
                    MultiDataEntrySyncPayload.TYPE,
                    MultiDataEntrySyncPayload.STREAM_CODEC,
                    MultiDataEntrySyncPayload::handle
            );

            registrar.playToClient(
                    EntitySavedDataSyncPayload.TYPE,
                    EntitySavedDataSyncPayload.STREAM_CODEC,
                    EntitySavedDataSyncPayload::handle
            );

            registrar.playToServer(
                    ServerConfigChangePayload.TYPE,
                    ServerConfigChangePayload.STREAM_CODEC,
                    ServerConfigChangePayload::handle
            );

            registrar.playToClient(
                    ServerConfigSyncPayload.TYPE,
                    ServerConfigSyncPayload.STREAM_CODEC,
                    ServerConfigSyncPayload::handle
            );
        }
    }

    @Mod.EventBusSubscriber(modid = Utils.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static class Events
    {
        @SubscribeEvent
        public static void registerReloadListeners(AddReloadListenerEvent event)
        {
            event.addListener(new DataEntry.DataEntryReloadListener());
            event.addListener(new DataEntry.MultiEntry.ListDataEntryReloadListener());
        }

        @SubscribeEvent
        public static void tagsUpdatedEvent(TagsUpdatedEvent event)
        {
            if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD && ServerLifecycleHooks.getCurrentServer() != null)
            {
                //sync data entries
                PacketDistributorNeo.sendToAllPlayers(
                        new DataEntrySyncPayload(
                                DataEntry.MAP.entrySet().stream()
                                        .filter(entry -> DataEntry.SYNC_ENTRIES_BY_ID.containsKey(entry.getKey().rl()))
                                        .toList()
                        )
                );

                //sync multi entries
                PacketDistributorNeo.sendToAllPlayers(
                        new MultiDataEntrySyncPayload(
                                DataEntry.MultiEntry.MAP.entrySet().stream()
                                        .filter(entry -> DataEntry.MultiEntry.SYNC_ENTRIES_BY_ID.containsKey(entry.getKey().path()))
                                        .toList()
                        )
                );
            }
        }

        @SubscribeEvent
        public static void playerLoggedInEvent(PlayerEvent.PlayerLoggedInEvent event)
        {
            if (event.getEntity() instanceof ServerPlayer player)
            {
                //sync data entries
                PacketDistributorNeo.sendToPlayer(player,
                        new DataEntrySyncPayload(
                                DataEntry.MAP.entrySet().stream()
                                        .filter(entry -> DataEntry.SYNC_ENTRIES_BY_ID.containsKey(entry.getKey().rl()))
                                        .toList()
                        )
                );

                //sync multi entries
                PacketDistributorNeo.sendToPlayer(player,
                        new MultiDataEntrySyncPayload(
                                DataEntry.MultiEntry.MAP.entrySet().stream()
                                        .filter(entry -> DataEntry.MultiEntry.SYNC_ENTRIES_BY_ID.containsKey(entry.getKey().path()))
                                        .toList()
                        )
                );
            }
        }

        @SubscribeEvent
        public static void startTrackingEvent(PlayerEvent.StartTracking event)
        {
            if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof SyncedSavedDataEntity synced)
                PacketDistributorNeo.sendToPlayer(player, synced.createSyncPayload());
        }

        @SubscribeEvent
        public static void playerLoggedInSyncSelf(PlayerEvent.PlayerLoggedInEvent event)
        {
            if (event.getEntity() instanceof ServerPlayer player && player instanceof SyncedSavedDataEntity synced)
                PacketDistributorNeo.sendToPlayer(player, synced.createSyncPayload());
        }

        //forge 1.20.1 has no tick event for every entity, so server-side synced entities are tracked here
        private static final Set<Entity> SYNCED_ENTITIES = Collections.newSetFromMap(new WeakHashMap<>());

        @SubscribeEvent
        public static void entityJoinLevelEvent(EntityJoinLevelEvent event)
        {
            if (!event.getLevel().isClientSide() && event.getEntity() instanceof SyncedSavedDataEntity)
                SYNCED_ENTITIES.add(event.getEntity());
        }

        @SubscribeEvent
        public static void entityLeaveLevelEvent(EntityLeaveLevelEvent event)
        {
            if (!event.getLevel().isClientSide())
                SYNCED_ENTITIES.remove(event.getEntity());
        }

        @SubscribeEvent
        public static void serverTickEvent(TickEvent.ServerTickEvent event)
        {
            if (event.phase != TickEvent.Phase.END) return;

            for (Entity entity : List.copyOf(SYNCED_ENTITIES))
            {
                if (entity.isRemoved() || !(entity instanceof SyncedSavedDataEntity synced)) continue;

                int interval = synced.savedDataSyncInterval();
                if (interval > 0 && entity.tickCount % interval == 0)
                    synced.syncSavedData();
            }
        }
    }
}
