package com.saqueadores.voice;

import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.registry.ModSounds;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** Decide cuándo habla un saqueador y reproduce el audio. Solo en el servidor. */
public final class VoiceController {
    /** Ticks que se considera que el saqueador está hablando después de decir algo. */
    private static final long SPEAKING_TICKS = 60;
    private static final double GROUP_RADIUS = 16;

    private final SaqueadorEntity owner;
    private final Map<Situation, Long> lastTime = new EnumMap<>(Situation.class);
    private final Map<Situation, Integer> timesSaid = new EnumMap<>(Situation.class);
    private long busyUntil = Long.MIN_VALUE / 2;
    private long nextChatter = -1;
    private long nextCombatLine = -1;
    private Situation lastSituation;

    public VoiceController(SaqueadorEntity owner) {
        this.owner = owner;
    }

    static long cooldown(Situation s) {
        return switch (s) {
            case CHARLA, MUERTE -> 0;
            case HERIDO -> 60;
            case RECARGA, GRANADA, TE_MATO -> 100;
            case COMBATE -> 160;
            default -> 200;
        };
    }

    /**
     * Intenta decir algo de la situación. Devuelve true si lo mandó a sonar (si el paquete de voces no tiene audios
     * para esa situación, los jugadores no oyen nada).
     */
    public boolean say(Situation s) {
        if (owner.level().isClientSide) {
            return false;
        }
        long now = owner.level().getGameTime();
        boolean urgent = s == Situation.MUERTE;
        // El grito de contacto corta cualquier otra frase (las que no tienen audio en el paquete de voces igual
        // ocupan el turno); solo lo frena su espera o que otro del grupo acabe de gritar contacto.
        boolean contact = s == Situation.CONTACTO;
        if (!urgent) {
            if (!contact && now < busyUntil) {
                return false;
            }
            if (!VoiceRules.ready(now, lastTime.getOrDefault(s, Long.MIN_VALUE / 2), cooldown(s))) {
                return false;
            }
            if (someoneElseSpeaking(now, contact)) {
                return false;
            }
        }
        float volume = s.loud() ? 2.0F : 1.6F;
        owner.level().playSound(null, owner.getX(), owner.getEyeY(), owner.getZ(), ModSounds.voice(s),
                SoundSource.HOSTILE, volume, pitch());
        lastTime.put(s, now);
        timesSaid.merge(s, 1, Integer::sum);
        busyUntil = now + SPEAKING_TICKS;
        lastSituation = s;
        return true;
    }

    /** Cada saqueador tiene un tono de voz un poco distinto. */
    private float pitch() {
        return 0.92F + (Math.floorMod(owner.getUUID().hashCode(), 17)) / 100.0F;
    }

    private boolean someoneElseSpeaking(long now, boolean onlyContact) {
        AABB box = owner.getBoundingBox().inflate(GROUP_RADIUS);
        for (SaqueadorEntity other : owner.level().getEntitiesOfClass(SaqueadorEntity.class, box)) {
            if (other != owner && other.voice().busyUntil > now
                    && (!onlyContact || other.voice().lastSituation == Situation.CONTACTO)) {
                return true;
            }
        }
        return false;
    }

    /** Llamado al cambiar de estado. */
    public void onStateChange(AwarenessState before, AwarenessState after) {
        VoiceRules.onStateChange(before, after).ifPresent(this::say);
        if (after == AwarenessState.ALERTA) {
            nextCombatLine = owner.level().getGameTime() + 160 + owner.getRandom().nextInt(140);
        }
    }

    /** Charla cuando está tranquilo y hay alguien cerca, frases sueltas en combate, aviso de granada. */
    public void tick(AwarenessState state, boolean inCombat) {
        long now = owner.level().getGameTime();
        if (now % 10 == 0 && grenadeNearby()) {
            say(Situation.GRANADA);
        }
        if (state == AwarenessState.TRANQUILO && !inCombat) {
            if (nextChatter < 0) {
                nextChatter = now + 200 + owner.getRandom().nextInt(800);
            } else if (now >= nextChatter) {
                nextChatter = now + 400 + owner.getRandom().nextInt(800);
                if (playerWithin(32)) {
                    say(Situation.CHARLA);
                }
            }
        } else if (inCombat && nextCombatLine >= 0 && now >= nextCombatLine) {
            nextCombatLine = now + 160 + owner.getRandom().nextInt(140);
            say(Situation.COMBATE);
        }
    }

    private boolean playerWithin(double r) {
        for (Player p : owner.level().players()) {
            if (!p.isSpectator() && p.distanceToSqr(owner) <= r * r) {
                return true;
            }
        }
        return false;
    }

    private boolean grenadeNearby() {
        for (Entity e : owner.level().getEntities(owner, owner.getBoundingBox().inflate(8))) {
            var key = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
            if (key != null && key.getPath().contains("grenade")) {
                return true;
            }
        }
        return false;
    }

    public Optional<Situation> lastSituation() {
        return Optional.ofNullable(lastSituation);
    }

    public int timesSaid(Situation s) {
        return timesSaid.getOrDefault(s, 0);
    }

    public boolean isSpeaking() {
        return owner.level().getGameTime() < busyUntil;
    }
}
