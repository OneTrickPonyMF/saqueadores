package com.saqueadores.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.saqueadores.SaqueadoresConfig;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;

/** /saqueador spawn [cantidad], estado, patrulla [tamaño], patrullas y vida <porcentaje> (para probar). */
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
