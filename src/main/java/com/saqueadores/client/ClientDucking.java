package com.saqueadores.client;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.SaqueadoresMod;
import com.saqueadores.player.DuckFader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** Mientras el jugador se muere, el resto de los sonidos baja de a poco; sus propios quejidos no. */
public final class ClientDucking {
    private static final DuckFader FADER = new DuckFader(20);

    private ClientDucking() {}

    /** Un tick del cliente; {@code dying} = el jugador de esta PC tiene poca vida. */
    public static void tick(boolean dying) {
        float level = SaqueadoresConfig.CLIENT.dyingSurroundVolume.get().floatValue();
        if (FADER.tick(dying, level)) {
            // Recalcula el volumen de lo que ya está sonando (pasa por SoundEngineMixin).
            Minecraft mc = Minecraft.getInstance();
            mc.getSoundManager().updateSourceVolume(SoundSource.AMBIENT,
                    mc.options.getSoundSourceVolume(SoundSource.AMBIENT));
        }
    }

    public static void reset() {
        while (FADER.tick(false, 1F)) {
            // vuelve a 1
        }
    }

    /** Factor de volumen para un sonido: 1 para los quejidos del jugador, el del atenuador para el resto. */
    public static float factorFor(SoundInstance sound) {
        float f = FADER.factor();
        if (f >= 1F || sound == null) {
            return 1F;
        }
        ResourceLocation id = sound.getLocation();
        if (id != null && SaqueadoresMod.MOD_ID.equals(id.getNamespace()) && id.getPath().startsWith("voz.jugador")) {
            return 1F;
        }
        return f;
    }
}
