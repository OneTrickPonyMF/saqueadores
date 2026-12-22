package com.saqueadores.registry;

import com.saqueadores.SaqueadoresMod;
import com.saqueadores.player.PlayerSound;
import com.saqueadores.voice.Situation;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Un sonido por situación ({@code saqueadores:voz.<situacion>}). Los audios no van en el mod: los pone el paquete de
 * voces ({@code kubejs/assets/saqueadores}), que se arma con "actualizar_voces.bat" y se recarga con F3+T.
 * Una situación sin audios en el paquete simplemente no suena.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, SaqueadoresMod.MOD_ID);

    private static final Map<Situation, RegistryObject<SoundEvent>> VOICES = new EnumMap<>(Situation.class);

    static {
        for (Situation s : Situation.values()) {
            String name = "voz." + s.id();
            VOICES.put(s, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                    new ResourceLocation(SaqueadoresMod.MOD_ID, name))));
        }
    }

    private static final Map<PlayerSound, RegistryObject<SoundEvent>> PLAYER = new EnumMap<>(PlayerSound.class);

    static {
        for (PlayerSound s : PlayerSound.values()) {
            String name = "voz." + s.id();
            PLAYER.put(s, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                    new ResourceLocation(SaqueadoresMod.MOD_ID, name))));
        }
    }

    private ModSounds() {}

    public static SoundEvent player(PlayerSound s) {
        return PLAYER.get(s).get();
    }

    public static SoundEvent voice(Situation s) {
        return VOICES.get(s).get();
    }
}
