package com.wdiscute.utils;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Set;
import java.util.function.Consumer;

//not vanilla's net.minecraft.world.level.portal.TeleportTransition: kept so code written against 1.21.1 works unchanged
public record TeleportTransition(ServerLevel sl, Vec3 pos, Vec3 movements, float pitch, float yaw, Consumer<Player> onTeleport)
{
    public void teleport(ServerPlayer player)
    {
        //same as 1.21.1: the camera only resets when changing levels
        player.teleportTo(sl, pos.x, pos.y, pos.z, Set.of(), pitch, yaw, sl != player.level());
        onTeleport.accept(player);
    }
}
