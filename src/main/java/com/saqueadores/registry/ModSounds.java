package com.saqueadores.registry;

import com.saqueadores.SaqueadoresMod;
import com.saqueadores.voice.Situation;
import com.saqueadores.voice.VoiceCatalog;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Un sonido por audio de voz ({@code saqueadores:voz.<situacion>.<n>}), para elegir el archivo desde el mod. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, SaqueadoresMod.MOD_ID);

    private static final Map<Situation, List<RegistryObject<SoundEvent>>> VOICES = new EnumMap<>(Situation.class);

    static {
        for (Situation s : Situation.values()) {
            List<RegistryObject<SoundEvent>> list = new ArrayList<>();
            for (int i = 1; i <= VoiceCatalog.count(s); i++) {
                String name = "voz." + s.id() + "." + i;
                list.add(SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                        new ResourceLocation(SaqueadoresMod.MOD_ID, name))));
            }
            VOICES.put(s, list);
        }
    }

    private ModSounds() {}

    /** El sonido del audio número {@code index} (desde 0) de la situación. */
    public static SoundEvent voice(Situation s, int index) {
        return VOICES.get(s).get(index).get();
    }
}
