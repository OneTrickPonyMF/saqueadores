package com.saqueadores.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.SaqueadoresMod;
import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.patrol.PatrolData;
import com.saqueadores.patrol.PatrolMath;
import com.saqueadores.patrol.PatrolSpawner;
import com.saqueadores.registry.ModEntities;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;

/** /saqueador spawn, estado, patrulla, patrullas, campamento, campamentos y vida (para probar). */
public final class SaqueadorCommand {
    private SaqueadorCommand() {}

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("saqueador")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("spawn")
                        .executes(c -> spawn(c.getSource(), 1))
                        .then(Commands.argument("cantidad", IntegerArgumentType.integer(1, 10))
                                .executes(c -> spawn(c.getSource(), IntegerArgumentType.getInteger(c, "cantidad")))))
                .then(Commands.literal("estado")
                        .executes(c -> estado(c.getSource())))
                .then(Commands.literal("patrulla")
                        .executes(c -> patrulla(c.getSource(), 0))
                        .then(Commands.argument("tamano", IntegerArgumentType.integer(1, 10))
                                .executes(c -> patrulla(c.getSource(), IntegerArgumentType.getInteger(c, "tamano")))))
                .then(Commands.literal("patrullas")
                        .executes(c -> patrullas(c.getSource())))
                .then(Commands.literal("campamento")
                        .then(Commands.literal("adelantar").executes(c -> adelantar(c.getSource())))
                        .then(Commands.argument("tipo", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(CAMP_TYPES, b))
                                .executes(c -> campamento(c.getSource(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(c, "tipo")))))
                .then(Commands.literal("campamentos").executes(c -> campamentos(c.getSource())))
                .then(Commands.literal("vida")
                        .then(Commands.argument("porcentaje", IntegerArgumentType.integer(1, 100))
                                .executes(c -> vida(c.getSource(), IntegerArgumentType.getInteger(c, "porcentaje"))))));
    }

    public static int spawn(CommandSourceStack src, int count) {
        ServerLevel level = src.getLevel();
        Vec3 pos = src.getPosition();
        int made = 0;
        for (int i = 0; i < count; i++) {
            SaqueadorEntity e = ModEntities.SAQUEADOR.get().create(level);
            if (e == null) {
                continue;
            }
            double ox = count == 1 ? 0 : (level.random.nextDouble() - 0.5) * 4;
            double oz = count == 1 ? 0 : (level.random.nextDouble() - 0.5) * 4;
            e.moveTo(pos.x + ox, pos.y, pos.z + oz, level.random.nextFloat() * 360F, 0F);
            e.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(pos)), MobSpawnType.COMMAND, null, null);
            if (level.addFreshEntity(e)) {
                made++;
            }
        }
        final int n = made;
        src.sendSuccess(() -> Component.translatable("commands.saqueadores.spawn", n), true);
        return made;
    }

    /** Hace aparecer una patrulla donde está quien usa el comando (sin las reglas de distancia). */
    public static int patrulla(CommandSourceStack src, int size) {
        ServerLevel level = src.getLevel();
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        int n = size > 0 ? size : PatrolMath.size(level.random.nextDouble(), cfg.patrolMinSize.get(), cfg.patrolMaxSize.get());
        BlockPos pos = BlockPos.containing(src.getPosition());
        List<SaqueadorEntity> made = PatrolSpawner.spawnGroupAt(level, spreadNear(level, pos, n), true,
                MobSpawnType.COMMAND);
        if (made.isEmpty()) {
            src.sendFailure(Component.translatable("commands.saqueadores.patrulla.cancelada"));
            return 0;
        }
        src.sendSuccess(() -> Component.translatable("commands.saqueadores.patrulla", made.size()), true);
        return made.size();
    }

    private static List<BlockPos> spreadNear(ServerLevel level, BlockPos pos, int n) {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            BlockPos p = pos.offset(i == 0 ? 0 : level.random.nextInt(5) - 2, 0, i == 0 ? 0 : level.random.nextInt(5) - 2);
            out.add(level.getBlockState(p).getCollisionShape(level, p).isEmpty() ? p : pos);
        }
        return out;
    }

    public static final List<String> CAMP_TYPES = List.of("casa_barricada", "control_ruta", "estacion_servicio");

    /** Pone un campamento centrado donde está quien usa el comando (el piso reemplaza el bloque de abajo). */
    public static int campamento(CommandSourceStack src, String type) {
        ServerLevel level = src.getLevel();
        ResourceLocation id = new ResourceLocation(SaqueadoresMod.MOD_ID, "campamento/" + type);
        java.util.Optional<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate> t =
                level.getStructureManager().get(id);
        if (!CAMP_TYPES.contains(type) || t.isEmpty()) {
            src.sendFailure(Component.translatable("commands.saqueadores.campamento.no_existe", type));
            return 0;
        }
        net.minecraft.core.Vec3i size = t.get().getSize();
        BlockPos origin = BlockPos.containing(src.getPosition()).below().offset(-size.getX() / 2, 0, -size.getZ() / 2);
        t.get().placeInWorld(level, origin, origin,
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), level.random, 2);
        com.saqueadores.camp.CampManager.afterManualPlace(level, origin, size.getX(), size.getY(), size.getZ());
        src.sendSuccess(() -> Component.translatable("commands.saqueadores.campamento", type), true);
        return 1;
    }

    /** Hace que el campamento vacío más cercano (a menos de 64 bloques) reaparezca en su próxima revisión. */
    public static int adelantar(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        com.saqueadores.camp.CampData data = com.saqueadores.camp.CampData.get(level);
        String dim = level.dimension().location().toString();
        String best = null;
        double bestD = 64 * 64;
        for (String key : data.registry().all().keySet()) {
            if (!com.saqueadores.camp.CampData.dimensionOf(key).equals(dim)) {
                continue;
            }
            double d = com.saqueadores.camp.CampData.posOf(key).distToCenterSqr(src.getPosition());
            if (d < bestD) {
                bestD = d;
                best = key;
            }
        }
        if (best == null) {
            src.sendFailure(Component.translatable("commands.saqueadores.campamento.ninguno"));
            return 0;
        }
        com.saqueadores.camp.CampRegistry.Camp camp = data.registry().get(best);
        if (camp.alive > 0) {
            src.sendFailure(Component.translatable("commands.saqueadores.campamento.con_gente", camp.alive));
            return 0;
        }
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        data.setEmptySince(best, com.saqueadores.camp.CampData.now(level)
                - cfg.campRespawnDays.get() * com.saqueadores.camp.CampRules.DAY_TICKS - 1);
        int dist = (int) Math.sqrt(bestD);
        int need = cfg.campRespawnPlayerDistance.get();
        src.sendSuccess(() -> Component.translatable("commands.saqueadores.campamento.adelantar", dist, need), false);
        return 1;
    }

    /** Lista los campamentos registrados y su estado. */
    public static int campamentos(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        com.saqueadores.camp.CampData data = com.saqueadores.camp.CampData.get(level);
        long now = com.saqueadores.camp.CampData.now(level);
        int days = SaqueadoresConfig.COMMON.campRespawnDays.get();
        var all = data.registry().all();
        src.sendSuccess(() -> Component.translatable("commands.saqueadores.campamentos", all.size()), false);
        for (var e : all.entrySet()) {
            BlockPos p = com.saqueadores.camp.CampData.posOf(e.getKey());
            String where = p.getX() + " " + p.getY() + " " + p.getZ();
            com.saqueadores.camp.CampRegistry.Camp c = e.getValue();
            Component line;
            if (!c.initialized) {
                line = Component.translatable("commands.saqueadores.campamentos.sin_iniciar", c.type, where);
            } else if (c.alive > 0) {
                line = Component.translatable("commands.saqueadores.campamentos.lleno", c.type, where, c.alive);
            } else {
                long left = c.emptySince < 0 ? days
                        : Math.max(0, days - (now - c.emptySince) / com.saqueadores.camp.CampRules.DAY_TICKS);
                line = Component.translatable("commands.saqueadores.campamentos.vacio", c.type, where, left);
            }
            src.sendSuccess(() -> line, false);
        }
        return all.size();
    }

    /** Para probar los sonidos del jugador: deja su vida en ese porcentaje (con First Aid, cada parte). */
    public static int vida(CommandSourceStack src, int percent) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer p = src.getPlayerOrException();
        com.saqueadores.player.PlayerSounds.setHealthPercent(p, percent);
        src.sendSuccess(() -> Component.translatable("commands.saqueadores.vida", percent), false);
        return percent;
    }

    /** Cuántas patrullas hay, cuántas tendría que haber y cuándo es el próximo intento. */
    public static int patrullas(CommandSourceStack src) {
        ServerLevel ow = src.getServer().overworld();
        PatrolData data = PatrolData.get(ow);
        long now = PatrolData.now(ow);
        int count = data.registry().count();
        int target = PatrolSpawner.targetPatrols(ow);
        int next = PatrolSpawner.secondsToNextAttempt();
        boolean on = SaqueadoresConfig.COMMON.patrolsEnabled.get();
        src.sendSuccess(() -> Component.translatable("commands.saqueadores.patrullas", count, target,
                on ? Component.translatable("commands.saqueadores.patrullas.proximo", next)
                        : Component.translatable("commands.saqueadores.patrullas.apagadas")), false);
        for (var e : data.registry().entries()) {
            long minutes = (now - e.getValue().lastContact) / 1200L;
            int alive = e.getValue().alive;
            src.sendSuccess(() -> Component.translatable("commands.saqueadores.patrullas.linea", alive, minutes), false);
        }
        return count;
    }

    public static int estado(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        Vec3 pos = src.getPosition();
        Player player = src.getEntity() instanceof Player p ? p : null;
        List<SaqueadorEntity> list = level.getEntitiesOfClass(SaqueadorEntity.class, new AABB(pos, pos).inflate(32));
        if (list.isEmpty()) {
            src.sendFailure(Component.translatable("commands.saqueadores.estado.ninguno"));
            return 0;
        }
        for (SaqueadorEntity e : list) {
            double s = player == null ? 0 : e.awareness().suspicion(player.getUUID());
            String gun = e.gun().hasGun() ? e.gun().weaponClass().name().toLowerCase() + " " + e.gun().currentAmmo()
                    + "+" + e.gun().magazines() + "c" : "sin arma";
            src.sendSuccess(() -> Component.translatable("commands.saqueadores.estado.linea",
                    Math.round(e.distanceTo(src.getEntity() != null ? src.getEntity() : e)),
                    Component.translatable("saqueadores.estado." + e.state().name().toLowerCase()),
                    Math.round(s), gun), false);
        }
        return list.size();
    }
}
