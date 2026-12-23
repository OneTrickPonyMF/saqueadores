package com.saqueadores.patrol;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Hace aparecer patrullas en el Overworld: una cada N jugadores con tope, lejos de todos y fuera de su vista.
 * Pasa por el evento de aparición de Forge, así InControl (u otro mod) puede cancelarla.
 */
public final class PatrolSpawner {
    private static int timer;

    private PatrolSpawner() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        if (++timer < cfg.patrolSpawnSeconds.get() * 20) {
            return;
        }
        timer = 0;
        if (cfg.patrolsEnabled.get()) {
            tick(event.getServer().overworld());
        }
    }

    /** Segundos que faltan para el próximo intento. */
    public static int secondsToNextAttempt() {
        return Math.max(0, SaqueadoresConfig.COMMON.patrolSpawnSeconds.get() - timer / 20);
    }

    public static long despawnTicks() {
        return SaqueadoresConfig.COMMON.patrolDespawnMinutes.get() * 1200L;
    }

    public static List<ServerPlayer> countedPlayers(ServerLevel overworld) {
        return overworld.players().stream().filter(p -> !p.isSpectator()).toList();
    }

    public static int targetPatrols(ServerLevel overworld) {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        return PatrolMath.targetPatrols(countedPlayers(overworld).size(), cfg.playersPerPatrol.get(),
                cfg.maxPatrols.get());
    }

    /** Un intento: borra las patrullas vencidas y, si faltan, hace aparecer una. */
    public static void tick(ServerLevel overworld) {
        PatrolData data = PatrolData.get(overworld);
        data.pruneExpired(PatrolData.now(overworld), despawnTicks());
        List<ServerPlayer> players = countedPlayers(overworld);
        if (players.isEmpty() || data.registry().count() >= targetPatrols(overworld)) {
            return;
        }
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        ServerPlayer anchor = players.get(overworld.random.nextInt(players.size()));
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos pos = candidate(overworld, anchor, players);
            if (pos != null) {
                int size = PatrolMath.size(overworld.random.nextDouble(), cfg.patrolMinSize.get(),
                        cfg.patrolMaxSize.get());
                spawnGroupAt(overworld, spread(overworld, pos, size), true, MobSpawnType.EVENT);
                return;
            }
        }
    }

    /** Lugar en la superficie, en un anillo alrededor del jugador, lejos de todos y que nadie vea. */
    @Nullable
    private static BlockPos candidate(ServerLevel level, ServerPlayer anchor, List<ServerPlayer> players) {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        int min = cfg.patrolMinDistance.get();
        double[] off = PatrolMath.ringOffset(level.random.nextDouble(), level.random.nextDouble(), min,
                Math.max(min, cfg.patrolMaxDistance.get()));
        BlockPos pos = surface(level, Mth.floor(anchor.getX() + off[0]), Mth.floor(anchor.getZ() + off[1]));
        if (pos == null) {
            return null;
        }
        Vec3 head = Vec3.atBottomCenterOf(pos).add(0, 1.6, 0);
        for (ServerPlayer p : players) {
            double d2 = p.distanceToSqr(head);
            if (d2 < (double) min * min) {
                return null;
            }
            if (d2 < 160.0 * 160.0 && canSee(level, p, head)) {
                return null;
            }
        }
        return pos;
    }

    /** Suelo firme de la superficie en esa columna, sin agua y con lugar para pararse; null si no sirve. */
    @Nullable
    public static BlockPos surface(ServerLevel level, int x, int z) {
        BlockPos column = new BlockPos(x, level.getMinBuildHeight(), z);
        if (!level.hasChunkAt(column) || !level.isPositionEntityTicking(column)) {
            return null;
        }
        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        BlockPos below = pos.below();
        boolean ground = level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && level.getFluidState(below).isEmpty();
        boolean room = level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
        return ground && room ? pos : null;
    }

    private static boolean canSee(ServerLevel level, ServerPlayer p, Vec3 target) {
        HitResult hit = level.clip(new ClipContext(p.getEyePosition(), target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS;
    }

    /** Lugares para los integrantes: el primero en {@code pos}, el resto alrededor (a 1–3 bloques). */
    public static List<BlockPos> spread(ServerLevel level, BlockPos pos, int size) {
        List<BlockPos> out = new ArrayList<>();
        out.add(pos);
        for (int i = 1; i < size; i++) {
            BlockPos found = null;
            for (int t = 0; t < 8 && found == null; t++) {
                found = surface(level, pos.getX() + level.random.nextInt(7) - 3, pos.getZ() + level.random.nextInt(7) - 3);
                if (found != null && Math.abs(found.getY() - pos.getY()) > 3) {
                    found = null;
                }
            }
            out.add(found != null ? found : pos);
        }
        return out;
    }

    /**
     * Hace aparecer un grupo: el primero es el líder. Si {@code patrol}, lo anota en el registro (aparece y desaparece
     * solo). Devuelve los que aparecieron (vacío si se canceló la aparición del líder).
     */
    public static List<SaqueadorEntity> spawnGroupAt(ServerLevel level, List<BlockPos> positions, boolean patrol,
                                                     MobSpawnType type) {
        List<SaqueadorEntity> out = new ArrayList<>();
        if (patrol) {
            positions = positions.stream().filter(p -> !com.saqueadores.api.ProtectedAreas.isProtected(level,
                    p.getX() + 0.5, p.getY(), p.getZ() + 0.5)).toList();
        }
        UUID group = UUID.randomUUID();
        for (int i = 0; i < positions.size(); i++) {
            BlockPos p = positions.get(i);
            SaqueadorEntity e = ModEntities.SAQUEADOR.get().create(level);
            if (e == null) {
                continue;
            }
            e.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
            e.joinGroup(group, out.isEmpty(), patrol, out.size());
            ForgeEventFactory.onFinalizeSpawn(e, level, level.getCurrentDifficultyAt(p), type, null, null);
            if (e.isSpawnCancelled() || e.home() == null) {
                if (out.isEmpty()) {
                    return out;
                }
                continue;
            }
            if (level.addFreshEntity(e)) {
                out.add(e);
            }
        }
        if (patrol && !out.isEmpty()) {
            PatrolData.get(level).register(group, out.size(), PatrolData.now(level));
        }
        return out;
    }
}
