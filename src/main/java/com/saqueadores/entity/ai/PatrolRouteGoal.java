package com.saqueadores.entity.ai;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.patrol.PatrolMath;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Líder de un grupo, TRANQUILO: camina hasta un punto lejano (100–200 bloques) en tramos de unos 20 bloques,
 * se queda un rato y elige otro. Va despacio para que el resto lo siga.
 */
public class PatrolRouteGoal extends Goal {
    private static final double SPEED = 0.7;
    private static final double HOP = 20;

    private final SaqueadorEntity mob;
    @Nullable
    private Vec3 destination;
    private int pause;
    private int repath;

    public PatrolRouteGoal(SaqueadorEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean allowed() {
        return !mob.isFrozenForTest() && mob.isLeader() && mob.state() == AwarenessState.TRANQUILO
                && mob.currentEnemy() == null;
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
        if (destination == null) {
            destination = pickDestination();
        }
        repath = 0;
    }

    @Override
    public boolean canContinueToUse() {
        return allowed() && destination != null;
    }

    @Override
    public void tick() {
        if (destination == null || --repath > 0) {
            return;
        }
        repath = 20;
        if (horizontalDistance(destination) < 6) {
            arrived();
            return;
        }
        if (mob.getNavigation().isDone() && !moveHop()) {
            destination = null;
            pause = 40;
        }
    }

    private void arrived() {
        destination = null;
        mob.setHome(mob.blockPosition());
        pause = 100 + mob.getRandom().nextInt(101);
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    private double horizontalDistance(Vec3 p) {
        double dx = p.x - mob.getX();
        double dz = p.z - mob.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Nullable
    private Vec3 pickDestination() {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        // Las patrullas no entran a zonas protegidas (por ejemplo, los puestos de comercio de otro mod).
        double[] off = PatrolMath.firstAllowed(8,
                i -> PatrolMath.ringOffset(mob.getRandom().nextDouble(), mob.getRandom().nextDouble(),
                        cfg.routeMin.get(), cfg.routeMax.get()),
                o -> com.saqueadores.api.ProtectedAreas.isProtected(mob.level(), mob.getX() + o[0], mob.getY(),
                        mob.getZ() + o[1]));
        if (off == null) {
            return mob.position();
        }
        return new Vec3(mob.getX() + off[0], mob.getY(), mob.getZ() + off[1]);
    }

    /** Camina un tramo hacia el destino. Devuelve false si no hay por dónde (o el tramo no está cargado). */
    private boolean moveHop() {
        Vec3 dest = destination;
        double dist = horizontalDistance(dest);
        double step = Math.min(HOP, dist);
        double x = mob.getX() + (dest.x - mob.getX()) / dist * step;
        double z = mob.getZ() + (dest.z - mob.getZ()) / dist * step;
        BlockPos column = BlockPos.containing(x, mob.getY(), z);
        if (!mob.level().hasChunkAt(column)) {
            return false;
        }
        int y = mob.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        if (mob.getNavigation().moveTo(x, y, z, SPEED)) {
            return true;
        }
        Vec3 alt = LandRandomPos.getPosTowards(mob, 16, 7, dest);
        return alt != null && mob.getNavigation().moveTo(alt.x, alt.y, alt.z, SPEED);
    }
}
