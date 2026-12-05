package com.wdiscute.utils;

import com.wdiscute.utils.network.EntitySavedDataSyncPayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;

/**
 * Implement on an {@link Entity} subclass to have everything written in
 * {@code addAdditionalSaveData} mirrored to clients and read back through
 * {@code readAdditionalSaveData} on the client-side copy of the entity.
 * <p>
 * Synced automatically when a player starts tracking the entity, every
 * {@link #savedDataSyncInterval()} ticks if that is above 0, and whenever
 * {@link #syncSavedData()} is called on the server.
 * <p>
 * Override {@link #writeSyncedSavedData} / {@link #readSyncedSavedData} to sync
 * only a subset of the saved data instead of all of it.
 */
public interface SyncedSavedDataEntity
{
    /**
     * Sends the current saved data to every player tracking this entity (and to
     * the entity itself if it is a player). Does nothing on the client.
     */
    default void syncSavedData()
    {
        Entity self = (Entity) this;
        if (self.level() instanceof ServerLevel)
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(self, createSyncPayload());
    }

    /**
     * How often, in ticks, to sync automatically on the server. 0 or less disables periodic syncing.
     */
    default int savedDataSyncInterval()
    {
        return 0;
    }

    /**
     * Writes the data sent to the client. Defaults to the entity's {@code addAdditionalSaveData}.
     */
    default void writeSyncedSavedData(CompoundTag tag)
    {
        Internal.invoke(Internal.ADD_ADDITIONAL_SAVE_DATA, this, tag);
    }

    /**
     * Reads the data received on the client. Defaults to the entity's {@code readAdditionalSaveData}.
     */
    default void readSyncedSavedData(CompoundTag tag)
    {
        Internal.invoke(Internal.READ_ADDITIONAL_SAVE_DATA, this, tag);
    }

    /**
     * Called on the client after synced saved data has been read.
     */
    default void onSavedDataSynced()
    {
    }

    default EntitySavedDataSyncPayload createSyncPayload()
    {
        CompoundTag tag = new CompoundTag();
        writeSyncedSavedData(tag);
        return new EntitySavedDataSyncPayload(((Entity) this).getId(), tag);
    }

    default void applySyncedSavedData(CompoundTag tag)
    {
        readSyncedSavedData(tag);
        onSavedDataSynced();
    }

    final class Internal
    {
        private static final MethodHandle ADD_ADDITIONAL_SAVE_DATA = find("addAdditionalSaveData");
        private static final MethodHandle READ_ADDITIONAL_SAVE_DATA = find("readAdditionalSaveData");

        private Internal()
        {
        }

        private static MethodHandle find(String name)
        {
            try
            {
                Method method = Entity.class.getDeclaredMethod(name, CompoundTag.class);
                method.setAccessible(true);
                //unreflect keeps virtual dispatch, so subclass overrides are called
                return MethodHandles.lookup().unreflect(method);
            }
            catch (ReflectiveOperationException e)
            {
                throw new IllegalStateException("Could not access Entity#" + name, e);
            }
        }

        private static void invoke(MethodHandle handle, Object entity, CompoundTag tag)
        {
            try
            {
                handle.invoke((Entity) entity, tag);
            }
            catch (RuntimeException | Error e)
            {
                throw e;
            }
            catch (Throwable t)
            {
                throw new RuntimeException(t);
            }
        }
    }
}
