package com.saqueadores.player;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.awareness.NoiseEvents;
import com.saqueadores.network.LowHealthPacket;
import com.saqueadores.network.ModNetwork;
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
 * Cada medio segundo mira cómo está cada jugador. Parte rota y curado suenan una vez donde está. Poca vida es un
 * estado que se avisa a los clientes cercanos: ellos hacen sonar el quejido pegado al jugador, uno detrás del otro
 * (ver {@link BreathingLoop}), y lo cortan al curarse o morir. Con First Aid usa las partes del cuerpo; sin First Aid,
 * la vida normal.
 */
public final class PlayerSounds {
    private static final int INTERVAL = 10;
    private static final int LOW_RESEND_TICKS = 40;
    private static final Map<UUID, InjuryTracker> TRACKERS = new HashMap<>();
    /** Lo último que se avisó de cada jugador: si tenía poca vida y en qué tick. */
    private static final Map<UUID, long[]> LOW_SENT = new HashMap<>();
    private static long ticks;
    private static int timer;
    private static Boolean firstAid;

    private PlayerSounds() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        ticks++;
        if (++timer < INTERVAL) {
            return;
        }
        timer = 0;
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        if (!cfg.playerSoundsEnabled.get()) {
            TRACKERS.clear();
            LOW_SENT.clear();
            return;
        }
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
            if (p.isSpectator() || p.isCreative()) {
                continue;
            }
            online.add(p.getUUID());
            InjuryTracker t = TRACKERS.computeIfAbsent(p.getUUID(),
                    k -> new InjuryTracker(cfg.lowHealthPercent.get() / 100.0));
            PlayerSound s = t.update(snapshot(p), INTERVAL / 20.0, p.getRandom().nextDouble());
            if (s != null) {
                play(p, s);
            }
            updateLow(p, t.isLow(), s == PlayerSound.CURADO);
        }
        TRACKERS.keySet().retainAll(online);
        LOW_SENT.keySet().retainAll(online);
    }

    private static boolean firstAidLoaded() {
        if (firstAid == null) {
            firstAid = ModList.get().isLoaded("firstaid");
        }
        return firstAid;
    }

    /** Para probar: deja la vida del jugador en ese porcentaje (con First Aid, cada parte del cuerpo). */
    public static void setHealthPercent(ServerPlayer p, int percent) {
        if (firstAidLoaded() && FirstAidCompat.setPercent(p, percent)) {
            return;
        }
        p.setHealth(Math.max(1F, p.getMaxHealth() * percent / 100F));
    }

    static InjuryTracker.Snapshot snapshot(Player p) {
        return firstAidLoaded() ? FirstAidCompat.snapshot(p) : vanilla(p);
    }

    static InjuryTracker.Snapshot vanilla(Player p) {
        double fraction = p.getMaxHealth() > 0 ? p.getHealth() / p.getMaxHealth() : 1;
        return new InjuryTracker.Snapshot(fraction, 0, 0, false, p.isAlive() && !p.isDeadOrDying(), false);
    }

    /**
     * Avisa si cambió (o, mientras tenga poca vida, cada 2 s) a él y a los jugadores cercanos. Si sonó el alivio,
     * avisa que se corte el audio que esté sonando.
     */
    private static void updateLow(ServerPlayer p, boolean low, boolean cut) {
        long[] last = LOW_SENT.get(p.getUUID());
        boolean wasLow = last != null && last[0] == 1;
        boolean due = low && (last == null || ticks - last[1] >= LOW_RESEND_TICKS);
        boolean cutNow = cut && (low || wasLow);
        if (low == wasLow && !due && !cutNow) {
            return;
        }
        LOW_SENT.put(p.getUUID(), new long[] {low ? 1 : 0, ticks});
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        LowHealthPacket msg = new LowHealthPacket(p.getId(), low, cutNow, cfg.lowHealthMinSeconds.get() * 20,
                cfg.lowHealthMaxSeconds.get() * 20);
        double r = cfg.playerSoundRange.get() + 16.0;
        for (ServerPlayer other : p.serverLevel().players()) {
            if (other == p || other.distanceToSqr(p) <= r * r) {
                ModNetwork.send(other, msg);
            }
        }
    }

    /** Hace sonar un sonido suelto en la posición del jugador (lo oyen él y los que estén cerca). */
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
