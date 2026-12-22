package com.saqueadores.entity.ai;

import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.camp.CampManager;
import com.saqueadores.camp.CampRole;
import com.saqueadores.entity.SaqueadorEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

/** Guardia de campamento, de día y TRANQUILO: camina entre puntos del perímetro y se queda un rato en cada uno. */
public class CampGuardGoal extends Goal {
    private final SaqueadorEntity mob;
    private int pause;

    public CampGuardGoal(SaqueadorEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean allowed() {
        return !mob.isFrozenForTest() && mob.campPos() != null && mob.campRole() == CampRole.GUARDIA
                && !mob.level().isNight() && mob.state() == AwarenessState.TRANQUILO && mob.currentEnemy() == null;
    }

    @Override
    public boolean canUse() {
        if (!allowed()) {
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
        if (mob.level() instanceof ServerLevel level) {
            BlockPos p = CampManager.perimeter(level, mob.campPos());
            if (p != null) {
                mob.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.6);
            }
        }
    }

    @Override
    public boolean canContinueToUse() {
        return allowed() && !mob.getNavigation().isDone();
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        pause = 80 + mob.getRandom().nextInt(121);
    }
}
