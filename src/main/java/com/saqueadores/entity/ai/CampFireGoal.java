package com.saqueadores.entity.ai;

import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.camp.CampManager;
import com.saqueadores.camp.CampRole;
import com.saqueadores.entity.SaqueadorEntity;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Saqueador de campamento TRANQUILO que va a la fogata (los "sentados" siempre; de noche, todos): camina a su
 * asiento, se sienta y mira el fuego.
 */
public class CampFireGoal extends Goal {
    private final SaqueadorEntity mob;
    @Nullable
    private BlockPos seat;
    private int repath;

    public CampFireGoal(SaqueadorEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean allowed() {
        return !mob.isFrozenForTest() && mob.campPos() != null
                && (mob.campRole() == CampRole.SENTADO || mob.level().isNight())
                && mob.state() == AwarenessState.TRANQUILO && mob.currentEnemy() == null;
    }

    @Override
    public boolean canUse() {
        return allowed();
    }

    @Override
    public boolean canContinueToUse() {
        return allowed();
    }

    @Override
    public void start() {
        seat = mob.level() instanceof ServerLevel level ? CampManager.seat(level, mob.campPos(), mob.campSeat()) : null;
        repath = 0;
    }

    @Override
    public void tick() {
        BlockPos fire = mob.campPos().above();
        if (seat == null) {
            mob.getLookControl().setLookAt(fire.getX() + 0.5, fire.getY() + 0.3, fire.getZ() + 0.5);
            return;
        }
        double d2 = mob.distanceToSqr(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5);
        if (d2 > 0.8 * 0.8) {
            mob.setSitting(false);
            if (--repath <= 0) {
                repath = 20;
                mob.getNavigation().moveTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5, 0.6);
            }
        } else {
            mob.getNavigation().stop();
            mob.setSitting(true);
            mob.getLookControl().setLookAt(fire.getX() + 0.5, fire.getY() + 0.3, fire.getZ() + 0.5);
        }
    }

    @Override
    public void stop() {
        mob.setSitting(false);
        seat = null;
    }
}
