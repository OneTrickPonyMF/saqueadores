package com.saqueadores.player;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.awareness.NoiseEvents;
import com.saqueadores.registry.ModSounds;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

/**
 * Cada medio segundo mira cómo está cada jugador y, si corresponde, hace sonar su quejido: lo oyen él y los jugadores
 * cercanos. Con First Aid usa las partes del cuerpo; sin First Aid, la vida normal.
 */
public final class PlayerSounds {
    private static final int INTERVAL = 10;
    private static final Map<UUID, InjuryTracker> TRACKERS = new HashMap<>();
    private static int timer;
    private static Boolean firstAid;

    private PlayerSounds() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++timer < INTERVAL) {
            return;
        }
        timer = 0;
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        if (!cfg.playerSoundsEnabled.get()) {
            TRACKERS.clear();
            return;
        }
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
            if (p.isSpectator() || p.isCreative()) {
                continue;
            }
            online.add(p.getUUID());
            InjuryTracker t = TRACKERS.computeIfAbsent(p.getUUID(), k -> new InjuryTracker(
                    cfg.lowHealthPercent.get() / 100.0, cfg.lowHealthMinSeconds.get(), cfg.lowHealthMaxSeconds.get()));
            PlayerSound s = t.update(snapshot(p), INTERVAL / 20.0, p.getRandom().nextDouble());
            if (s != null) {
                play(p, s);
            }
        }
        TRACKERS.keySet().retainAll(online);
    }

    private static boolean firstAidLoaded() {
        if (firstAid == null) {
            firstAid = ModList.get().isLoaded("firstaid");
        }
        return firstAid;
    }

    static InjuryTracker.Snapshot snapshot(Player p) {
        return firstAidLoaded() ? FirstAidCompat.snapshot(p) : vanilla(p);
    }

    static InjuryTracker.Snapshot vanilla(Player p) {
        double fraction = p.getMaxHealth() > 0 ? p.getHealth() / p.getMaxHealth() : 1;
        return new InjuryTracker.Snapshot(fraction, 0, 0, false, p.isAlive() && !p.isDeadOrDying(), false);
    }

    /** Hace sonar el quejido en la posición del jugador (lo oyen él y los que estén cerca). */
    public static void play(ServerPlayer p, PlayerSound s) {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        float volume = Math.max(0.1F, cfg.playerSoundRange.get() / 16F);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.player(s), SoundSource.PLAYERS, volume,
                0.95F + p.getRandom().nextFloat() * 0.1F);
        if (cfg.raidersHearInjured.get()) {
            NoiseEvents.notifyNearby(p.level(), p.position(), cfg.raidersHearInjuredRange.get());
        }
    }
}
