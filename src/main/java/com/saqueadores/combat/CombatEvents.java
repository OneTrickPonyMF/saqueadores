package com.saqueadores.combat;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.awareness.Perception;
import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.voice.Situation;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

/** Daño de los tiros de los saqueadores y voces por muertes. */
public final class CombatEvents {
    private CombatEvents() {}

    /** Los tiros de un saqueador pegan menos que los de un jugador (configurable). */
    @SubscribeEvent
    public static void onHurtByGun(EntityHurtByGunEvent.Pre event) {
        if (event.getLogicalSide() != LogicalSide.SERVER || !(event.getAttacker() instanceof SaqueadorEntity)) {
            return;
        }
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        event.setBaseAmount((float) (event.getBaseAmount() * cfg.damageMultiplier.get()));
        float cap = cfg.headshotMultiplierMax.get().floatValue();
        if (event.getHeadshotMultiplier() > cap) {
            event.setHeadshotMultiplier(cap);
        }
    }

    /** Anota qué jugador le pegó a un miembro de campamento (para el evento de campamento vaciado). */
    @SubscribeEvent
    public static void onCampMemberHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getEntity() instanceof SaqueadorEntity s && s.campPos() != null
                && s.level() instanceof net.minecraft.server.level.ServerLevel level
                && event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player p) {
            com.saqueadores.camp.CampManager.memberHurtByPlayer(level, s.campPos(), p.getUUID());
        }
    }

    /** Golpe cuerpo a cuerpo de un saqueador (el que golpea es el saqueador mismo, no una bala). */
    @SubscribeEvent
    public static void onMeleeHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (event.getSource().getDirectEntity() instanceof SaqueadorEntity) {
            event.setAmount((float) (event.getAmount() * SaqueadoresConfig.COMMON.meleeDamageMultiplier.get()));
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) {
            return;
        }
        if (victim instanceof Player && event.getSource().getEntity() instanceof SaqueadorEntity killer) {
            killer.voice().say(Situation.TE_MATO);
        }
        if (victim instanceof SaqueadorEntity dead) {
            for (SaqueadorEntity other : victim.level().getEntitiesOfClass(SaqueadorEntity.class,
                    dead.getBoundingBox().inflate(24))) {
                if (other != dead && other.isAlive() && other.getSensing().hasLineOfSight(dead)) {
                    other.awareness().hear(Perception.vec(dead.position()));
                    other.voice().say(Situation.COMPANERO_CAIDO);
                }
            }
        }
    }
}
