package com.saqueadores.entity.ai;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.tacz.GunHandler;
import com.saqueadores.tacz.WeaponClass;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import java.util.EnumSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Combate con línea de visión: mantiene la distancia de su arma, se mueve de costado, dispara con TACZ
 * después de un tiempo de reacción, recarga y, sin munición, saca un cuchillo o se aleja.
 */
public class GunAttackGoal extends Goal {
    private final SaqueadorEntity mob;
    private LivingEntity enemy;
    private int reactionLeft;
    private int fireCooldown;
    private int burstLeft;
    private final RepathTimer repath = new RepathTimer();
    private int strafeTicks;
    private float strafeDir = 1;
    private int meleeCooldown;

    public GunAttackGoal(SaqueadorEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.isFrozenForTest()) {
            return false;
        }
        LivingEntity e = mob.currentEnemy();
        return e != null && e.isAlive() && mob.getSensing().hasLineOfSight(e);
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        repath.reset();
        enemy = mob.currentEnemy();
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        int min = cfg.reactionMinTicks.get();
        int max = Math.max(min, cfg.reactionMaxTicks.get());
        reactionLeft = min + mob.getRandom().nextInt(max - min + 1);
        burstLeft = 0;
        mob.setAggressive(true);
    }

    @Override
    public void stop() {
        enemy = null;
        mob.getNavigation().stop();
        mob.getMoveControl().strafe(0, 0);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity current = mob.currentEnemy();
        if (current != null) {
            enemy = current;
        }
        if (enemy == null) {
            return;
        }
        mob.getLookControl().setLookAt(enemy, 30.0F, 30.0F);
        GunHandler gun = mob.gun();
        if (gun.hasGun() && gun.isOutOfAmmo()) {
            mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        }
        if (!gun.hasGun()) {
            meleeTick();
            return;
        }
        moveForRange(gun.weaponClass());
        if (reactionLeft > 0) {
            reactionLeft--;
            return;
        }
        if (--fireCooldown > 0) {
            return;
        }
        double dist = mob.distanceTo(enemy);
        boolean moving = mob.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
        int light = mob.level().getMaxLocalRawBrightness(enemy.blockPosition());
        float inaccuracy = (float) (3.0 + 0.15 * dist + (moving ? 4.0 : 0.0) + (light < 7 ? 3.0 : 0.0));
        ShootResult r = gun.tryShoot(enemy, inaccuracy);
        fireCooldown = nextDelay(r, gun);
    }

    /** Ráfagas cortas con armas automáticas; disparos espaciados con las demás. */
    private int nextDelay(ShootResult r, GunHandler gun) {
        if (r == ShootResult.COOL_DOWN || r == ShootResult.IS_DRAWING || r == ShootResult.IS_BOLTING
                || r == ShootResult.NOT_DRAW || r == ShootResult.NEED_BOLT) {
            return 2;
        }
        if (r == ShootResult.IS_RELOADING || r == ShootResult.NO_AMMO) {
            return 10;
        }
        if (r != ShootResult.SUCCESS) {
            return 20;
        }
        IGun g = IGun.getIGunOrNull(gun.stack());
        boolean auto = g != null && g.getFireMode(gun.stack()) == FireMode.AUTO;
        if (auto) {
            if (burstLeft <= 0) {
                burstLeft = 3 + mob.getRandom().nextInt(4);
            }
            burstLeft--;
            return burstLeft > 0 ? 1 : 12 + mob.getRandom().nextInt(10);
        }
        return 6 + mob.getRandom().nextInt(10);
    }

    private void moveForRange(WeaponClass c) {
        double dist = mob.distanceTo(enemy);
        if (dist > c.maxRange) {
            mob.getMoveControl().strafe(0, 0);
            if (repath.due(dist, mob.getNavigation().isDone(), mob.getRandom().nextDouble())) {
                mob.getNavigation().moveTo(enemy, 1.0);
            }
            return;
        }
        if (dist < c.minRange) {
            if (!mob.getNavigation().isDone()) {
                return;
            }
            Vec3 away = DefaultRandomPos.getPosAway(mob, 8, 4, enemy.position());
            if (away != null) {
                mob.getNavigation().moveTo(away.x, away.y, away.z, 1.0);
                return;
            }
        }
        repath.reset();
        mob.getNavigation().stop();
        if (--strafeTicks <= 0) {
            strafeTicks = 20 + mob.getRandom().nextInt(21);
            strafeDir = mob.getRandom().nextBoolean() ? 1 : -1;
        }
        mob.getMoveControl().strafe(0, strafeDir * 0.5F);
    }

    private void meleeTick() {
        double dist = mob.distanceTo(enemy);
        if (mob.getMainHandItem().isEmpty() && mob.getHealth() < mob.getMaxHealth() * 0.5) {
            if (mob.getNavigation().isDone()) {
                Vec3 away = DefaultRandomPos.getPosAway(mob, 16, 7, enemy.position());
                if (away != null) {
                    mob.getNavigation().moveTo(away.x, away.y, away.z, 1.1);
                }
            }
            return;
        }
        if (repath.due(dist, mob.getNavigation().isDone(), mob.getRandom().nextDouble())) {
            mob.getNavigation().moveTo(enemy, 1.1);
        }
        mob.getLookControl().setLookAt(enemy, 30F, 30F);
        if (--meleeCooldown <= 0 && dist < 2.5) {
            meleeCooldown = 20;
            mob.swing(InteractionHand.MAIN_HAND);
            mob.doHurtTarget(enemy);
        }
    }
}
