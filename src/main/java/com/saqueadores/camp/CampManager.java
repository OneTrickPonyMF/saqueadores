package com.saqueadores.camp;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.SaqueadoresMod;
import com.saqueadores.block.CampCoreBlockEntity;
import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.patrol.PatrolMath;
import com.saqueadores.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Vida de un campamento: la primera vez que la zona se activa aparece la gente y se anotan los cofres; cuando muere el
 * último, cuenta los días; pasados, si nadie está cerca, no hay camas ni reclamo, vuelve la gente y se recargan los
 * cofres que siguen en su lugar. Nunca reconstruye bloques.
 */
public final class CampManager {
    public static final ResourceLocation LOOT = new ResourceLocation(SaqueadoresMod.MOD_ID, "chests/campamento");
    /** Revisiones seguidas sin ver a nadie del campamento para darlo por vacío (6 × 5 s). */
    private static final int MISSES_TO_EMPTY = 6;
    private static final int SEATS = 6;

    private CampManager() {}

    public static int radius() {
        return SaqueadoresConfig.COMMON.campRadius.get();
    }

    public static void check(ServerLevel level, BlockPos core, CampCoreBlockEntity be) {
        CampData data = CampData.get(level);
        String key = CampData.key(level, core);
        CampRegistry.Camp camp = data.getOrCreate(key, be.type());
        long now = CampData.now(level);
        if (!camp.initialized) {
            int n = spawnMembers(level, core);
            data.populated(key, n, findChests(level, core));
            if (n == 0) {
                data.markEmpty(key, now);
            }
            return;
        }
        if (camp.alive > 0) {
            if (countMembers(level, core) > 0) {
                be.misses = 0;
            } else if (++be.misses >= MISSES_TO_EMPTY) {
                be.misses = 0;
                data.markEmpty(key, now);
            }
            return;
        }
        if (camp.emptySince < 0) {
            data.markEmpty(key, now);
            return;
        }
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        int days = cfg.campRespawnDays.get();
        if (now - camp.emptySince < days * CampRules.DAY_TICKS) {
            return;
        }
        boolean playerNear = playerNear(level, core, cfg.campRespawnPlayerDistance.get());
        boolean bed = !playerNear && hasBed(level, core);
        boolean claimed = !playerNear && !bed && isClaimed(level, core);
        if (CampRules.shouldRepopulate(camp.emptySince, now, days, playerNear, bed, claimed)) {
            repopulate(level, core);
        }
    }

    /** Vuelve la gente y se recargan los cofres (también lo usan las pruebas). */
    public static int repopulate(ServerLevel level, BlockPos core) {
        CampData data = CampData.get(level);
        String key = CampData.key(level, core);
        CampRegistry.Camp camp = data.registry().get(key);
        if (camp == null) {
            return 0;
        }
        int n = spawnMembers(level, core);
        refillChests(level, camp.chests);
        data.repopulated(key, n);
        return n;
    }

    /**
     * Después de poner un campamento a mano: busca el núcleo y cambia los cofres por cofres nuevos con botín (con Lootr,
     * los suyos). Devuelve el núcleo o null.
     */
    @Nullable
    public static BlockPos afterManualPlace(ServerLevel level, BlockPos origin, int sizeX, int sizeY, int sizeZ) {
        for (BlockPos p : BlockPos.betweenClosed(origin, origin.offset(sizeX - 1, sizeY - 1, sizeZ - 1))) {
            if (level.getBlockEntity(p) instanceof CampCoreBlockEntity) {
                BlockPos core = p.immutable();
                refillChests(level, findChests(level, core));
                return core;
            }
        }
        return null;
    }

    /** Quién pegó a miembros de cada campamento y cuándo (tick del juego), para el evento de campamento vaciado. */
    private static final java.util.Map<String, java.util.Map<java.util.UUID, Long>> HITS = new java.util.HashMap<>();
    private static final long HIT_MEMORY = 6000;

    public static void memberHurtByPlayer(ServerLevel level, BlockPos core, java.util.UUID player) {
        HITS.computeIfAbsent(CampData.key(level, core), k -> new java.util.HashMap<>()).put(player, level.getGameTime());
    }

    public static void memberDied(ServerLevel level, BlockPos core) {
        String key = CampData.key(level, core);
        CampData data = CampData.get(level);
        com.saqueadores.camp.CampRegistry.Camp camp = data.registry().get(key);
        boolean hadPeople = camp != null && camp.alive > 0;
        data.memberDied(key, CampData.now(level));
        if (hadPeople && camp.alive == 0) {
            long now = level.getGameTime();
            java.util.Set<java.util.UUID> who = new java.util.HashSet<>();
            HITS.getOrDefault(key, java.util.Map.of()).forEach((id, t) -> {
                if (now - t <= HIT_MEMORY) {
                    who.add(id);
                }
            });
            HITS.remove(key);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new com.saqueadores.api.CampClearedEvent(level, core, who));
        }
    }

    // ---------- gente ----------

    private static int spawnMembers(ServerLevel level, BlockPos core) {
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        int n = PatrolMath.size(level.random.nextDouble(), cfg.campMinMembers.get(), cfg.campMaxMembers.get());
        int made = 0;
        for (int i = 0; i < n; i++) {
            CampRole role = CampRules.roleFor(i, n);
            BlockPos at = role == CampRole.SENTADO ? seat(level, core, i) : perimeter(level, core);
            if (at == null) {
                at = standNear(level, core.getX(), core.getZ(), core.getY() + 1);
            }
            if (at == null) {
                continue;
            }
            SaqueadorEntity e = ModEntities.SAQUEADOR.get().create(level);
            if (e == null) {
                continue;
            }
            e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
            e.joinCamp(core, role, i);
            ForgeEventFactory.onFinalizeSpawn(e, level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null, null);
            if (e.isSpawnCancelled() || e.home() == null) {
                continue;
            }
            e.setHome(core);
            if (level.addFreshEntity(e)) {
                made++;
            }
        }
        return made;
    }

    private static int countMembers(ServerLevel level, BlockPos core) {
        AABB box = new AABB(core).inflate(96);
        return level.getEntitiesOfClass(SaqueadorEntity.class, box, e -> e.isAlive() && core.equals(e.campPos())).size();
    }

    /** Lugar del asiento {@code index} alrededor de la fogata (que está arriba del núcleo). */
    @Nullable
    public static BlockPos seat(ServerLevel level, BlockPos core, int index) {
        double[] off = CampRules.seatOffset(index % SEATS, SEATS, 2.5);
        return standNear(level, (int) Math.floor(core.getX() + 0.5 + off[0]), (int) Math.floor(core.getZ() + 0.5 + off[1]),
                core.getY() + 1);
    }

    /** Un punto al azar del perímetro (a 6–10 bloques del centro) donde se pueda estar parado. */
    @Nullable
    public static BlockPos perimeter(ServerLevel level, BlockPos core) {
        for (int t = 0; t < 8; t++) {
            double[] off = PatrolMath.ringOffset(level.random.nextDouble(), level.random.nextDouble(), 6, 10);
            BlockPos p = standNear(level, (int) Math.floor(core.getX() + off[0]), (int) Math.floor(core.getZ() + off[1]),
                    core.getY() + 1);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    /** Busca de arriba abajo (de y+4 a y-3) un lugar con piso firme y dos bloques libres. */
    @Nullable
    public static BlockPos standNear(ServerLevel level, int x, int z, int y) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dy = 4; dy >= -3; dy--) {
            p.set(x, y + dy, z);
            if (!level.isLoaded(p)) {
                return null;
            }
            BlockPos below = p.below();
            if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                    && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                    && level.getFluidState(p).isEmpty()) {
                return p.immutable();
            }
        }
        return null;
    }

    // ---------- cofres ----------

    private static Iterable<BlockPos> area(BlockPos core) {
        int r = radius();
        return BlockPos.betweenClosed(core.offset(-r, -4, -r), core.offset(r, 10, r));
    }

    static List<Long> findChests(ServerLevel level, BlockPos core) {
        List<Long> out = new ArrayList<>();
        for (BlockPos p : area(core)) {
            if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity) {
                out.add(p.asLong());
            }
        }
        return out;
    }

    /** En cada lugar donde sigue habiendo un cofre o barril, pone uno nuevo con botín (con Lootr, el suyo). */
    static void refillChests(ServerLevel level, List<Long> chests) {
        for (long l : chests) {
            BlockPos p = BlockPos.of(l);
            BlockEntity old = level.getBlockEntity(p);
            if (!(old instanceof RandomizableContainerBlockEntity)) {
                continue;
            }
            BlockState state = level.getBlockState(p);
            BlockState fresh = lootrVersion(state);
            level.removeBlockEntity(p);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
            level.setBlock(p, fresh, 3);
            if (level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c) {
                c.setLootTable(LOOT, level.random.nextLong());
            }
        }
    }

    /** Con Lootr, el cofre o barril equivalente de Lootr (botín aparte para cada jugador). */
    private static BlockState lootrVersion(BlockState state) {
        if (!ModList.get().isLoaded("lootr")) {
            return state;
        }
        String target = null;
        if (state.is(Blocks.CHEST)) {
            target = "lootr_chest";
        } else if (state.is(Blocks.BARREL)) {
            target = "lootr_barrel";
        } else if (state.is(Blocks.TRAPPED_CHEST)) {
            target = "lootr_trapped_chest";
        }
        if (target == null) {
            return state;
        }
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("lootr", target));
        if (block == null || block == Blocks.AIR) {
            return state;
        }
        BlockState out = block.defaultBlockState();
        for (Property<?> prop : state.getProperties()) {
            out = copy(state, out, prop);
        }
        return out;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> prop) {
        return to.hasProperty(prop) ? to.setValue(prop, from.getValue(prop)) : to;
    }

    // ---------- condiciones de reaparición ----------

    private static boolean playerNear(ServerLevel level, BlockPos core, int distance) {
        Vec3 c = Vec3.atCenterOf(core);
        double d2 = (double) distance * distance;
        return level.players().stream().anyMatch(p -> !p.isSpectator() && p.distanceToSqr(c) < d2);
    }

    public static boolean hasBed(ServerLevel level, BlockPos core) {
        for (BlockPos p : area(core)) {
            if (level.getBlockState(p).getBlock() instanceof BedBlock) {
                return true;
            }
        }
        return false;
    }

    private static boolean isClaimed(ServerLevel level, BlockPos core) {
        int r = radius();
        return FtbChunksCompat.isClaimed(level, core)
                || FtbChunksCompat.isClaimed(level, core.offset(r, 0, r))
                || FtbChunksCompat.isClaimed(level, core.offset(-r, 0, r))
                || FtbChunksCompat.isClaimed(level, core.offset(r, 0, -r))
                || FtbChunksCompat.isClaimed(level, core.offset(-r, 0, -r));
    }
}
