package com.saqueadores.mixin;

import com.saqueadores.client.ClientDucking;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Multiplica el volumen de cada sonido por el de {@link ClientDucking} (baja todo menos el quejido de quien muere). */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F",
            at = @At("RETURN"), cancellable = true, require = 0)
    private void saqueadores$duck(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        float f = ClientDucking.factorFor(sound);
        if (f < 1F) {
            cir.setReturnValue(cir.getReturnValue() * f);
        }
    }
}
