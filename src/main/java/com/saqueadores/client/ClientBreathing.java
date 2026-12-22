package com.saqueadores.client;

import com.saqueadores.SaqueadoresMod;
import com.saqueadores.network.LowHealthPacket;
import com.saqueadores.player.BreathingLoop;
import com.saqueadores.player.PlayerSound;
import com.saqueadores.registry.ModSounds;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Hace sonar el quejido de poca vida de cada jugador cercano, sin encimarse, y lo corta cuando deja de tener poca
 * vida. El propio se oye "en la cabeza" (sin posición) y baja el resto de los sonidos; el de otros sale de su cuerpo.
 */
@Mod.EventBusSubscriber(modid = SaqueadoresMod.MOD_ID, value = Dist.CLIENT)
public final class ClientBreathing {
    private static final int FIRST_DELAY = 40;
    /** Si el servidor deja de avisar (el jugador se alejó), se corta. */
    private static final int TIMEOUT = 100;

    private static final class Entry {
        final BreathingLoop loop = new BreathingLoop(FIRST_DELAY);
        SoundInstance current;
        int lastRefresh;
        int minPause;
        int maxPause;
    }

    private static final Map<Integer, Entry> ENTRIES = new HashMap<>();
    private static int ticks;

    private ClientBreathing() {}

    public static void apply(LowHealthPacket msg) {
        if (!msg.low()) {
            Entry e = ENTRIES.remove(msg.entityId());
            if (e != null) {
                stop(e);
            }
            return;
        }
        Entry e = ENTRIES.computeIfAbsent(msg.entityId(), k -> new Entry());
        e.loop.setLow(true);
        if (msg.cut()) {
            stop(e);
            e.loop.interrupt();
        }
        e.minPause = msg.pauseMinTicks();
        e.maxPause = msg.pauseMaxTicks();
        e.lastRefresh = ticks;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ENTRIES.values().forEach(ClientBreathing::stop);
            ENTRIES.clear();
            ClientDucking.reset();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        ticks++;
        for (Iterator<Map.Entry<Integer, Entry>> it = ENTRIES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Entry> me = it.next();
            Entry e = me.getValue();
            Entity entity = mc.level.getEntity(me.getKey());
            if (entity == null || !entity.isAlive() || ticks - e.lastRefresh > TIMEOUT) {
                stop(e);
                it.remove();
                continue;
            }
            boolean active = e.current != null && mc.getSoundManager().isActive(e.current);
            if (e.loop.tick(active, e.minPause, e.maxPause, entity.level().random.nextDouble())) {
                SoundEvent sound = ModSounds.player(PlayerSound.POCA_VIDA);
                float pitch = 0.95F + entity.level().random.nextFloat() * 0.1F;
                long seed = entity.level().random.nextLong();
                e.current = entity == mc.player
                        ? new SimpleSoundInstance(sound.getLocation(), SoundSource.PLAYERS, 1.0F, pitch,
                                RandomSource.create(seed), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true)
                        : new EntityBoundSoundInstance(sound, SoundSource.PLAYERS, 1.0F, pitch, entity, seed);
                mc.getSoundManager().play(e.current);
            }
        }
        Entry self = mc.player == null ? null : ENTRIES.get(mc.player.getId());
        ClientDucking.tick(self != null && self.loop.isLow());
    }

    private static void stop(Entry e) {
        if (e.current != null) {
            Minecraft.getInstance().getSoundManager().stop(e.current);
            e.current = null;
        }
    }
}
