package com.saqueadores.entity.ai;

import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.awareness.SuspicionTracker;
import com.saqueadores.entity.SaqueadorEntity;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.world.entity.ai.goal.Goal;

/** SOSPECHA: va despacio, con el arma arriba, al último lugar donde notó algo, y mira alrededor al llegar. */
public class InvestigateGoal extends Goal {
    private final SaqueadorEntity mob;
    private SuspicionTracker.Vec target;
    private int lookAroundTicks;
    private int recheck;

    public InvestigateGoal(SaqueadorEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return !mob.isFrozenForTest() && mob.state() == AwarenessState.SOSPECHA && mob.currentEnemy() == null
                && mob.awareness().pointOfInterest().isPresent();
    }

    @Override
    public void start() {
        goTo(mob.awareness().pointOfInterest().orElse(null));
    }

    private void goTo(SuspicionTracker.Vec v) {
        target = v;
        lookAroundTicks = 0;
        if (v != null) {
            mob.getNavigation().moveTo(v.x(), v.y(), v.z(), 0.7);
        }
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void tick() {
        if (--recheck <= 0) {
            recheck = 20;
            Optional<SuspicionTracker.Vec> poi = mob.awareness().pointOfInterest();
            if (poi.isPresent() && !poi.get().equals(target)) {
                goTo(poi.get());
            }
        }
        if (target == null) {
            return;
        }
        double d2 = mob.distanceToSqr(target.x(), target.y(), target.z());
        if (mob.getNavigation().isDone() || d2 < 4) {
            lookAroundTicks++;
            float yaw = mob.getYHeadRot() + (float) Math.sin(lookAroundTicks / 10.0) * 6.0F;
            mob.setYHeadRot(yaw);
        } else {
            mob.getLookControl().setLookAt(target.x(), target.y() + 1.5, target.z());
        }
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        target = null;
    }
}
