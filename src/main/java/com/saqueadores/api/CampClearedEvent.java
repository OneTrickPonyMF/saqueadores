package com.saqueadores.api;

import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.eventbus.api.Event;

/**
 * Un campamento quedó vacío porque murió su último miembro. {@code players}: los jugadores que dañaron a algún
 * miembro en los últimos 5 minutos de juego. Se publica en {@code MinecraftForge.EVENT_BUS}.
 */
public class CampClearedEvent extends Event {
    private final ServerLevel level;
    private final BlockPos core;
    private final Set<UUID> players;

    public CampClearedEvent(ServerLevel level, BlockPos core, Set<UUID> players) {
        this.level = level;
        this.core = core.immutable();
        this.players = Set.copyOf(players);
    }

    public ServerLevel level() {
        return level;
    }

    public BlockPos core() {
        return core;
    }

    public Set<UUID> players() {
        return players;
    }
}
