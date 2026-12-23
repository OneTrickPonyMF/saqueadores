package com.saqueadores.awareness;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.entity.SaqueadorEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

/** Lo que el saqueador ve y oye del mundo, traducido a la sospecha de {@link SuspicionTracker}. */
public final class Perception {
    private static final int MAX_SEE_THROUGH = 4;

    private Perception() {}

    /** Jugadores que cuentan: vivos, en supervivencia o aventura, visibles y fuera de zonas protegidas. */
    public static boolean isValidTarget(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && !p.isInvisible()
                && !com.saqueadores.api.ProtectedAreas.isProtected(p.level(), p.getX(), p.getY(), p.getZ());
    }

    public static SuspicionTracker.Vec vec(Vec3 v) {
        return new SuspicionTracker.Vec(v.x, v.y, v.z);
    }

    /** Revisa vista y oído contra los jugadores cercanos; {@code seconds} es el tiempo desde la revisión anterior. */
    public static void sample(SaqueadorEntity e, double seconds) {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        VisionSettings vs = cfg.vision();
        double range = cfg.perceptionRange.get();
        double steps = cfg.hearingSteps.get();
        Level level = e.level();
        Set<UUID> present = new HashSet<>();
        for (Player p : level.players()) {
            if (!isValidTarget(p) || p.distanceToSqr(e) > range * range) {
                continue;
            }
            present.add(p.getUUID());
            boolean seen = observe(e, p, seconds, vs);
            if (!seen && p.isSprinting() && !p.isCrouching() && p.distanceToSqr(e) <= steps * steps) {
                e.awareness().hear(vec(p.position()));
            }
        }
        List<UUID> gone = new ArrayList<>();
        for (UUID id : e.awareness().trackedPlayers()) {
            if (present.contains(id)) {
                continue;
            }
            Player p = level.getPlayerByUUID(id);
            if (p == null || !isValidTarget(p)) {
                gone.add(id);
            }
        }
        gone.forEach(e.awareness()::forget);
    }

    /** Suma sospecha si el saqueador ve al jugador. Devuelve true si lo vio. */
    public static boolean observe(SaqueadorEntity e, Player p, double seconds, VisionSettings vs) {
        Vec3 eye = e.getEyePosition();
        Vec3 target = p.getEyePosition();
        Vec3 to = target.subtract(eye);
        double dist = to.length();
        if (dist < 1e-3) {
            e.awareness().see(p.getUUID(), vs.baseGainPerSecond(), seconds, vec(p.position()));
            return true;
        }
        Vec3 look = e.getViewVector(1.0F);
        double cos = Math.max(-1, Math.min(1, look.dot(to.scale(1.0 / dist))));
        double angle = Math.toDegrees(Math.acos(cos));
        int light = e.level().getMaxLocalRawBrightness(p.blockPosition());
        if (VisionMath.gainPerSecond(vs, angle, dist, light, p.isCrouching(), p.isSprinting(), false) <= 0) {
            return false;
        }
        Sight sight = lineOfSight(e, eye, target);
        if (sight == Sight.BLOCKED) {
            Vec3 body = p.position().add(0, p.getBbHeight() * 0.5, 0);
            sight = lineOfSight(e, eye, body);
        }
        if (sight == Sight.BLOCKED) {
            return false;
        }
        double gain = VisionMath.gainPerSecond(vs, angle, dist, light, p.isCrouching(), p.isSprinting(),
                sight == Sight.PARTIAL);
        e.awareness().see(p.getUUID(), gain, seconds, vec(p.position()));
        return gain > 0;
    }

    enum Sight { CLEAR, PARTIAL, BLOCKED }

    /** Rayo de los ojos al punto: vidrio y hojas tapan en parte, el resto tapa del todo. */
    static Sight lineOfSight(SaqueadorEntity e, Vec3 from, Vec3 to) {
        Level level = e.level();
        boolean partial = false;
        Vec3 start = from;
        for (int i = 0; i <= MAX_SEE_THROUGH; i++) {
            BlockHitResult hit = level.clip(new ClipContext(start, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
            if (hit.getType() == HitResult.Type.MISS) {
                return partial ? Sight.PARTIAL : Sight.CLEAR;
            }
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (!isSeeThrough(state)) {
                return Sight.BLOCKED;
            }
            partial = true;
            Vec3 dir = to.subtract(start).normalize();
            start = hit.getLocation().add(dir.scale(0.6));
        }
        return Sight.BLOCKED;
    }

    static boolean isSeeThrough(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES);
    }
}
