package com.wdiscute.utils.network;

import com.wdiscute.utils.Utils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.nikdo53.neobackports.io.StreamCodec;
import net.nikdo53.neobackports.io.networking.CustomPacketPayload;
import net.nikdo53.neobackports.io.networking.IPayloadContext;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

public record ServerConfigSyncPayload(String fileName, byte[] bytes) implements CustomPacketPayload
{
    public static final Type<ServerConfigSyncPayload> TYPE =
            new Type<>(Utils.rl("wdutils", "server_config_sync"), ServerConfigSyncPayload.class);

    public static final StreamCodec<ServerConfigSyncPayload> STREAM_CODEC =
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

            ModConfig config = ConfigTracker.INSTANCE.fileMap().get(fileName);
            if (config != null)
                config.acceptSyncedConfig(bytes);
        });
    }

    private static void encode(FriendlyByteBuf buf, ServerConfigSyncPayload payload)
    {
        buf.writeUtf(payload.fileName);
        buf.writeByteArray(payload.bytes);
    }

    private static ServerConfigSyncPayload decode(FriendlyByteBuf buf)
    {
        return new ServerConfigSyncPayload(buf.readUtf(), buf.readByteArray());
    }
}
