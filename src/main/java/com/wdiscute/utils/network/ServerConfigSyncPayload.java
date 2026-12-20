package com.wdiscute.utils.network;

import com.wdiscute.utils.Utils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

public record ServerConfigSyncPayload(String fileName, byte[] bytes) implements CustomPacketPayload
{
    public static final Type<ServerConfigSyncPayload> TYPE =
            new Type<>(Utils.rl("wdutils", "server_config_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ServerConfigSyncPayload> STREAM_CODEC =
            StreamCodec.of(
                    ServerConfigSyncPayload::encode,
                    ServerConfigSyncPayload::decode
            );

    //the config file as saved on the server
    public static ServerConfigSyncPayload of(ModConfig config)
    {
        try
        {
            return new ServerConfigSyncPayload(config.getFileName(), Files.readAllBytes(config.getFullPath()));
        }
        catch (IOException e)
        {
            throw new UncheckedIOException(e);
        }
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
            //singleplayer already has it
            if (ServerLifecycleHooks.getCurrentServer() != null) return;

            ModConfig config = ModConfigs.getFileMap().get(fileName);
            if (config != null)
                ConfigTracker.acceptSyncedConfig(config, bytes);
        });
    }

    private static void encode(RegistryFriendlyByteBuf buf, ServerConfigSyncPayload payload)
    {
        buf.writeUtf(payload.fileName);
        buf.writeByteArray(payload.bytes);
    }

    private static ServerConfigSyncPayload decode(RegistryFriendlyByteBuf buf)
    {
        return new ServerConfigSyncPayload(buf.readUtf(), buf.readByteArray());
    }
}
