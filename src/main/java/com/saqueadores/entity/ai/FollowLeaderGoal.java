package com.saqueadores.entity.ai;

import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.entity.SaqueadorEntity;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Integrante de un grupo, TRANQUILO: camina en fila detrás del líder. */
public class FollowLeaderGoal extends Goal {
    private static final double START = 5;
    private static final double CLOSE = 2.5;

    private final SaqueadorEntity mob;
    @Nullable
    private SaqueadorEntity leader;
    private int repath;

    public FollowLeaderGoal(SaqueadorEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean allowed() {
        return !mob.isFrozenForTest() && mob.groupId() != null && !mob.isLeader()
                && mob.state() == AwarenessState.TRANQUILO && mob.currentEnemy() == null;
    }

    @Override
    public boolean canUse() {
        if (!allowed()) {
            return false;
        }
        leader = mob.groupLeader();
        return leader != null && mob.distanceToSqr(spot(leader)) > START * START;
    }

    @Override
    public boolean canContinueToUse() {
        return allowed() && leader != null && leader == mob.groupLeader()
                && mob.distanceToSqr(spot(leader)) > CLOSE * CLOSE;
    }

    @Override
    public void start() {
        repath = 0;
    }

    @Override
    public void tick() {
        if (leader == null) {
            return;
        }
        mob.getLookControl().setLookAt(leader, 30F, 30F);
        if (--repath > 0) {
            return;
        }
        repath = 10;
        Vec3 s = spot(leader);
        double speed = mob.distanceToSqr(leader) > 16 * 16 ? 1.0 : 0.85;
        mob.getNavigation().moveTo(s.x, s.y, s.z, speed);
    }

    @Override
    public void stop() {
        leader = null;
        mob.getNavigation().stop();
    }

    /** Su lugar en la fila: detrás del líder, alternando a izquierda y derecha. */
    private Vec3 spot(SaqueadorEntity l) {
        int n = Math.max(1, mob.slot());
        double back = 1.5 + 1.5 * ((n + 1) / 2);
        double side = (n % 2 == 1 ? 1.2 : -1.2);
        double yaw = Math.toRadians(l.getYRot());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        return new Vec3(l.getX() - fx * back + fz * side, l.getY(), l.getZ() - fz * back - fx * side);
    }
}
