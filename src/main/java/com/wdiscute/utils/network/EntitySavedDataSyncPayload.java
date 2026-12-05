package com.wdiscute.utils.network;

import com.wdiscute.utils.SyncedSavedDataEntity;
import com.wdiscute.utils.Utils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record EntitySavedDataSyncPayload(int entityId, CompoundTag data) implements CustomPacketPayload
{
    public static final Type<EntitySavedDataSyncPayload> TYPE =
            new Type<>(Utils.rl("wdutils", "entity_saved_data_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EntitySavedDataSyncPayload> STREAM_CODEC =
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
            Entity entity = context.player().level().getEntity(entityId);

            if (entity instanceof SyncedSavedDataEntity synced)
                synced.applySyncedSavedData(data);
        });
    }
}
