package com.saqueadores.player;

import ichttt.mods.firstaid.api.damagesystem.AbstractDamageablePart;
import ichttt.mods.firstaid.api.damagesystem.AbstractPlayerDamageModel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

/** Lee las partes del cuerpo de First Aid. Solo se carga si First Aid está instalado. */
final class FirstAidCompat {
    private static final Capability<AbstractPlayerDamageModel> HEALTH = CapabilityManager.get(new CapabilityToken<>() {});

    private FirstAidCompat() {}

    static InjuryTracker.Snapshot snapshot(Player p) {
        AbstractPlayerDamageModel model = p.getCapability(HEALTH).orElse(null);
        if (model == null) {
            return PlayerSounds.vanilla(p);
        }
        float current = 0;
        float max = 0;
        int broken = 0;
        int healers = 0;
        for (AbstractDamageablePart part : model) {
            current += Math.max(0, part.currentHealth);
            max += part.getMaxHealth();
            if (!part.canCauseDeath && part.currentHealth <= 0) {
                broken++;
            }
            if (part.activeHealer != null) {
                healers++;
            }
        }
        double fraction = max > 0 ? current / max : 1;
        return new InjuryTracker.Snapshot(fraction, broken, healers, model.getMorphineTicks() > 0,
                p.isAlive() && !p.isDeadOrDying(), true);
    }
}
