package com.saqueadores.entity.ai;

import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.entity.SaqueadorEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/** TRANQUILO y suelto (sin grupo ni campamento): camina entre puntos a 6–16 bloques de su lugar y se queda quieto en cada uno. */
public class PatrolGoal extends Goal {
    private final SaqueadorEntity mob;
    private int pause;

    public PatrolGoal(SaqueadorEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (mob.isFrozenForTest() || mob.groupId() != null || mob.campPos() != null || mob.state() != AwarenessState.TRANQUILO
                || mob.currentEnemy() != null) {
            return false;
        }
        if (pause > 0) {
            pause--;
            return false;
        }
        return true;
    }

    @Override
    public void start() {
        Vec3 dest = pickDestination();
        if (dest != null) {
            mob.getNavigation().moveTo(dest.x, dest.y, dest.z, 0.8);
        }
    }

    private Vec3 pickDestination() {
        BlockPos home = mob.home() != null ? mob.home() : mob.blockPosition();
        Vec3 homeVec = Vec3.atBottomCenterOf(home);
        if (mob.position().distanceTo(homeVec) > 16) {
            return LandRandomPos.getPosTowards(mob, 16, 7, homeVec);
        }
        for (int i = 0; i < 8; i++) {
            Vec3 p = LandRandomPos.getPos(mob, 16, 7);
            if (p != null && p.distanceTo(homeVec) >= 6 && p.distanceTo(homeVec) <= 16) {
                return p;
            }
        }
        return LandRandomPos.getPos(mob, 10, 7);
    }

    @Override
    public boolean canContinueToUse() {
        return !mob.isFrozenForTest() && mob.state() == AwarenessState.TRANQUILO && mob.currentEnemy() == null
                && !mob.getNavigation().isDone();
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        pause = 60 + mob.getRandom().nextInt(101);
    }
}
