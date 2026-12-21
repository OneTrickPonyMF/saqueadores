package com.saqueadores.entity.ai;

import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.awareness.SuspicionTracker;
import com.saqueadores.entity.SaqueadorEntity;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/** ALERTA sin ver al enemigo: va adonde lo vio por última vez y busca alrededor (8 bloques). */
public class SearchGoal extends Goal {
    private final SaqueadorEntity mob;
    private boolean reachedLastSeen;
    private int wait;

    public SearchGoal(SaqueadorEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.isFrozenForTest() || mob.state() != AwarenessState.ALERTA) {
            return false;
        }
        LivingEntity enemy = mob.currentEnemy();
        if (enemy != null && mob.getSensing().hasLineOfSight(enemy)) {
            return false;
        }
        return mob.awareness().pointOfInterest().isPresent();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        reachedLastSeen = false;
        Optional<SuspicionTracker.Vec> poi = mob.awareness().pointOfInterest();
        poi.ifPresent(v -> mob.getNavigation().moveTo(v.x(), v.y(), v.z(), 1.0));
    }

    @Override
    public void tick() {
        if (!mob.getNavigation().isDone()) {
            return;
        }
        if (!reachedLastSeen) {
            reachedLastSeen = true;
            wait = 20;
        }
        if (--wait > 0) {
            return;
        }
        wait = 30 + mob.getRandom().nextInt(30);
        Optional<SuspicionTracker.Vec> poi = mob.awareness().pointOfInterest();
        if (poi.isEmpty()) {
            return;
        }
        Vec3 center = new Vec3(poi.get().x(), poi.get().y(), poi.get().z());
        Vec3 p = LandRandomPos.getPosTowards(mob, 8, 4, center);
        if (p != null && p.distanceTo(center) <= 8) {
            mob.getNavigation().moveTo(p.x, p.y, p.z, 0.9);
        }
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }
}
