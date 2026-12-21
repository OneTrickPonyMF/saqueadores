package com.saqueadores.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.saqueadores.entity.SaqueadorEntity;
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

/** /saqueador spawn [cantidad] y /saqueador estado (para probar). */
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
                        .executes(c -> estado(c.getSource()))));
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
