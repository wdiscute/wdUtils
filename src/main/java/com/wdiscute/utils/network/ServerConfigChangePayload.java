package com.wdiscute.utils.network;

import com.wdiscute.utils.Utils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record ServerConfigChangePayload(String fileName, List<Change> changes) implements CustomPacketPayload
{
    public static final Type<ServerConfigChangePayload> TYPE =
            new Type<>(Utils.rl("wdutils", "server_config_change"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ServerConfigChangePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, ServerConfigChangePayload::fileName,
                    StreamCodec.composite(
                            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Change::path,
                            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Change::values,
                            Change::new
                    ).apply(ByteBufCodecs.list()), ServerConfigChangePayload::changes,
                    ServerConfigChangePayload::new
            );

    public record Change(List<String> path, List<String> values)
    {
    }

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }

    public void handle(IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (!(context.player() instanceof ServerPlayer sp)) return;

            ModConfig config = ModConfigs.getFileMap().get(fileName);
            if (config == null) return;
            if (config.getType() != ModConfig.Type.SYNCED) return;
            if (!Utils.CONFIG_SCREEN_MODS.contains(config.getModId())) return;
            if (!(config.getSpec() instanceof ModConfigSpec spec)) return;

            //only ops can change server configs
            if (!sp.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) return;

            for (Change change : changes)
            {
                if (!(spec.getValues().get(change.path) instanceof ModConfigSpec.ConfigValue<?> cv)) continue;

                ModConfigSpec.ValueSpec vs = spec.getSpec().get(change.path);
                Object parsed = parse(change.values, cv.getDefault());
                if (parsed == null) continue;
                if (!vs.test(parsed)) continue;

                set(cv, parsed);
            }
            spec.save();
        });
    }

    @SuppressWarnings("unchecked")
    public static void set(ModConfigSpec.ConfigValue<?> cv, Object o)
    {
        ((ModConfigSpec.ConfigValue<Object>) cv).set(o);
    }

    //config value as text, lists as one entry per element
    public static List<String> write(Object o)
    {
        List<String> values = new ArrayList<>();
        if (o instanceof List<?> list)
            for (Object element : list)
                values.add(String.valueOf(element));
        else if (o instanceof Enum<?> e)
            values.add(e.name());
        else
            values.add(String.valueOf(o));
        return values;
    }

    //text back to a value of the same type as the default
    public static Object parse(List<String> values, Object def)
    {
        if (def instanceof List<?> defList)
        {
            List<Object> list = new ArrayList<>();
            Object type = "";
            if (!defList.isEmpty())
                type = defList.get(0);

            for (String s : values)
            {
                Object element = parseSingle(s, type);
                if (element == null) return null;
                list.add(element);
            }
            return list;
        }

        if (values.size() != 1) return null;
        return parseSingle(values.get(0), def);
    }

    public static Object parseSingle(String text, Object type)
    {
        if (type instanceof Boolean)
            return Boolean.parseBoolean(text);

        if (type instanceof Enum<?> e)
        {
            for (Enum<?> constant : e.getDeclaringClass().getEnumConstants())
                if (constant.name().equals(text)) return constant;
            return null;
        }

        try
        {
            if (type instanceof Integer) return Integer.parseInt(text);
            if (type instanceof Long) return Long.parseLong(text);
            if (type instanceof Double) return Double.parseDouble(text);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
        return text;
    }
}
