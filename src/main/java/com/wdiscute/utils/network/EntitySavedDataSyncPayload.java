package com.wdiscute.utils.network;

import com.wdiscute.utils.SyncedSavedDataEntity;
import com.wdiscute.utils.Utils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.nikdo53.neobackports.io.StreamCodec;
import net.nikdo53.neobackports.io.networking.CustomPacketPayload;
import net.nikdo53.neobackports.io.networking.IPayloadContext;
import net.nikdo53.neobackports.io.utils.ByteBufCodecs;

public record EntitySavedDataSyncPayload(int entityId, CompoundTag data) implements CustomPacketPayload
{
    public static final Type<EntitySavedDataSyncPayload> TYPE =
            new Type<>(Utils.rl("wdutils", "entity_saved_data_sync"), EntitySavedDataSyncPayload.class);

    public static final StreamCodec<EntitySavedDataSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, EntitySavedDataSyncPayload::entityId,
                    ByteBufCodecs.TRUSTED_COMPOUND_TAG, EntitySavedDataSyncPayload::data,
                    EntitySavedDataSyncPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }

    public void handle(IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            Player player = context.player();
            if (player == null) return;

            Entity entity = player.level().getEntity(entityId);

            if (entity instanceof SyncedSavedDataEntity synced)
                synced.applySyncedSavedData(data);
        });
    }
}
