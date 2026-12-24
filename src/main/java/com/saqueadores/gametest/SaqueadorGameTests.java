package com.saqueadores.gametest;

import com.mojang.authlib.GameProfile;
import com.saqueadores.SaqueadoresMod;
import com.saqueadores.awareness.AwarenessState;
import com.saqueadores.awareness.Perception;
import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.registry.ModEntities;
import com.saqueadores.tacz.WeaponClass;
import com.saqueadores.tacz.WeaponLoadout;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.item.IGun;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Pruebas dentro del juego. La plantilla arranca una fila arriba del bloque de estructura: el piso está en y=1 y
 * los mobs se paran en y=2 (coordenadas relativas). Cada prueba que usa un jugador va en su propio lote para no ver a otros jugadores. */
@GameTestHolder(SaqueadoresMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class SaqueadorGameTests {
    private static final String T = "gametest/plataforma";
    private static final List<String> GLOCK = List.of("tacz:glock_17");
    private static final AtomicInteger PLAYERS = new AtomicInteger();
    /** Canal falso de cada jugador de prueba: ahí quedan los paquetes que le manda el servidor. */
    private static final java.util.Map<UUID, EmbeddedChannel> CHANNELS = new java.util.concurrent.ConcurrentHashMap<>();

    // ---------- ayudas ----------

    /** Jugador de supervivencia real, en la lista de jugadores, parado en la posición relativa dada. */
    private static ServerPlayer survivalPlayer(GameTestHelper h, BlockPos rel) {
        return testPlayer(h, rel, false);
    }

    private static ServerPlayer testPlayer(GameTestHelper h, BlockPos rel, boolean creative) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "prueba" + PLAYERS.incrementAndGet())) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return creative;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        channel.attr(Connection.ATTRIBUTE_PROTOCOL).set(ConnectionProtocol.PLAY);
        CHANNELS.put(p.getUUID(), channel);
        level.getServer().getPlayerList().placeNewPlayer(connection, p);
        p.setGameMode(creative ? GameType.CREATIVE : GameType.SURVIVAL);
        Vec3 abs = h.absoluteVec(Vec3.atBottomCenterOf(rel));
        p.teleportTo(level, abs.x, abs.y, abs.z, 0F, 0F);
        return p;
    }

    private static void removePlayer(GameTestHelper h, ServerPlayer p) {
        h.getLevel().getServer().getPlayerList().remove(p);
        CHANNELS.remove(p.getUUID());
    }

    /** Vacía los paquetes que recibió el jugador y dice si alguno era el sonido {@code saqueadores:<path>}. */
    private static boolean receivedSound(ServerPlayer p, String path) {
        EmbeddedChannel ch = CHANNELS.get(p.getUUID());
        boolean found = false;
        Object o;
        while (ch != null && (o = ch.readOutbound()) != null) {
            if (o instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket sp
                    && sp.getSound().value().getLocation().equals(new net.minecraft.resources.ResourceLocation(
                            SaqueadoresMod.MOD_ID, path))) {
                found = true;
            }
        }
        return found;
    }

    /** Vacía los paquetes que recibió el jugador y dice si alguno era del canal del mod. */
    private static boolean receivedModPacket(ServerPlayer p) {
        EmbeddedChannel ch = CHANNELS.get(p.getUUID());
        boolean found = false;
        Object o;
        while (ch != null && (o = ch.readOutbound()) != null) {
            if (o instanceof net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket c
                    && c.getIdentifier().equals(com.saqueadores.network.ModNetwork.CHANNEL_ID)) {
                found = true;
            }
        }
        return found;
    }

    /** Saqueador quieto mirando hacia +Z (sigue viendo y oyendo). */
    private static SaqueadorEntity frozen(GameTestHelper h, BlockPos rel) {
        SaqueadorEntity e = h.spawn(ModEntities.SAQUEADOR.get(), rel);
        e.setFrozenForTest(true);
        e.setYRot(0F);
        e.setYBodyRot(0F);
        e.setYHeadRot(0F);
        e.setXRot(0F);
        return e;
    }

    private static void equipGlock(GameTestHelper h, SaqueadorEntity e) {
        ItemStack gun = WeaponLoadout.create(e.getRandom(), GLOCK);
        e.gun().equip(gun, WeaponClass.PISTOLA, 3);
    }

    private static void day(GameTestHelper h) {
        h.getLevel().setDayTime(6000);
    }

    /** Pone luz de bloque sobre el jugador: el servidor de pruebas no siempre tiene luz del cielo en la plantilla. */
    private static void lightUp(GameTestHelper h, BlockPos playerRel) {
        h.setBlock(playerRel.above(2), net.minecraft.world.level.block.Blocks.GLOWSTONE);
    }

    /** Qué tapa la vista entre el saqueador y el jugador (para los mensajes de error). */
    private static String sight(GameTestHelper h, SaqueadorEntity e, ServerPlayer p) {
        net.minecraft.world.phys.BlockHitResult hit = h.getLevel().clip(new net.minecraft.world.level.ClipContext(
                e.getEyePosition(), p.getEyePosition(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, e));
        String what = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? "nada"
                : h.getLevel().getBlockState(hit.getBlockPos()) + " en " + hit.getBlockPos();
        return " | saqueador " + e.blockPosition() + " mira " + Math.round(e.getYHeadRot()) + "°, jugador "
                + p.blockPosition() + " (" + p.level().dimension().location() + ", vivo " + p.isAlive()
                + "), tapa: " + what + ", luz " + h.getLevel().getMaxLocalRawBrightness(p.blockPosition())
                + ", sospecha " + Math.round(e.awareness().suspicion(p.getUUID()));
    }

    // ---------- Tarea 4: entidad ----------

    @GameTest(template = T, batch = "entidad")
    public static void spawnsTranquiloWith24Hp(GameTestHelper h) {
        BlockPos rel = new BlockPos(4, 2, 4);
        SaqueadorEntity e = h.spawn(ModEntities.SAQUEADOR.get(), rel);
        h.succeedWhen(() -> {
            h.assertTrue(e.getMaxHealth() == 24.0F, "vida máxima " + e.getMaxHealth());
            h.assertTrue(e.state() == AwarenessState.TRANQUILO, "estado " + e.state());
            h.assertTrue(h.absolutePos(rel).equals(e.home()), "home " + e.home());
        });
    }

    @GameTest(template = T, batch = "entidad")
    public static void nbtRoundTrip(GameTestHelper h) {
        SaqueadorEntity e = h.spawn(ModEntities.SAQUEADOR.get(), new BlockPos(4, 2, 4));
        e.setVariant(2);
        e.setHome(h.absolutePos(new BlockPos(5, 2, 5)));
        equipGlock(h, e);
        CompoundTag tag = new CompoundTag();
        e.saveWithoutId(tag);
        SaqueadorEntity copy = ModEntities.SAQUEADOR.get().create(h.getLevel());
        h.assertTrue(copy != null, "no se pudo crear");
        copy.load(tag);
        h.assertTrue(copy.variant() == 2, "variante " + copy.variant());
        h.assertTrue(h.absolutePos(new BlockPos(5, 2, 5)).equals(copy.home()), "home " + copy.home());
        h.assertTrue(copy.gun().magazines() == 3, "cargadores " + copy.gun().magazines());
        h.assertTrue(copy.gun().weaponClass() == WeaponClass.PISTOLA, "tipo " + copy.gun().weaponClass());
        h.assertTrue(copy.state() == AwarenessState.TRANQUILO, "estado " + copy.state());
        h.succeed();
    }

    @GameTest(template = T, batch = "entidad")
    public static void commandSpawnsThree(GameTestHelper h) {
        Vec3 abs = h.absoluteVec(new Vec3(8, 2, 3));
        CommandSourceStack src = h.getLevel().getServer().createCommandSourceStack()
                .withLevel(h.getLevel()).withPosition(abs).withPermission(4).withSuppressedOutput();
        h.getLevel().getServer().getCommands().performPrefixedCommand(src, "saqueador spawn 3");
        h.succeedWhen(() -> {
            int n = h.getLevel().getEntitiesOfClass(SaqueadorEntity.class, new AABB(abs, abs).inflate(5)).size();
            h.assertTrue(n == 3, "saqueadores: " + n);
        });
    }

    // ---------- Tarea 5: armas de TACZ ----------

    @GameTest(template = T, batch = "armas")
    public static void spawnedHoldsLoadedTaczGun(GameTestHelper h) {
        SaqueadorEntity e = h.spawn(ModEntities.SAQUEADOR.get(), new BlockPos(4, 2, 4));
        e.equipLoadout(WeaponClass.PISTOLA);
        ItemStack hand = e.getMainHandItem();
        IGun g = IGun.getIGunOrNull(hand);
        h.assertTrue(g != null, "en la mano tiene " + hand);
        h.assertTrue(g.getCurrentAmmoCount(hand) > 0, "sin munición");
        h.assertTrue(e.gun().magazines() == 3, "cargadores " + e.gun().magazines());
        h.succeed();
    }

    @GameTest(template = T, batch = "cuerpo")
    public static void meleeLoadoutIsNotAGun(GameTestHelper h) {
        SaqueadorEntity e = h.spawn(ModEntities.SAQUEADOR.get(), new BlockPos(4, 2, 4));
        ItemStack axe = WeaponLoadout.createMelee(e.getRandom(), List.of("minecraft:iron_axe"));
        h.assertTrue(axe.is(Items.IRON_AXE), "con la lista de hacha dio " + axe);
        ItemStack missing = WeaponLoadout.createMelee(e.getRandom(), List.of("lrtactical:dagger", "nada:no_existe"));
        h.assertTrue(missing.is(Items.IRON_SWORD), "sin LR Tactical tendría que dar espada: " + missing);
        e.equipLoadout(WeaponClass.CUERPO_A_CUERPO);
        h.assertTrue(!e.getMainHandItem().isEmpty(), "mano vacía");
        h.assertTrue(!e.gun().hasGun(), "le dio un arma de fuego: " + e.getMainHandItem());
        h.succeed();
    }

    @GameTest(template = T, batch = "cuerpo")
    public static void meleeHitUsesDamageMultiplier(GameTestHelper h) {
        SaqueadorEntity e = frozen(h, new BlockPos(4, 2, 4));
        e.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        net.minecraft.world.entity.animal.Pig pig = h.spawn(EntityType.PIG, new BlockPos(4, 2, 6));
        h.runAfterDelay(3, () -> {
            float before = pig.getHealth();
            e.doHurtTarget(pig);
            float dealt = before - pig.getHealth();
            double expected = 9.0 * com.saqueadores.SaqueadoresConfig.COMMON.meleeDamageMultiplier.get();
            h.assertTrue(Math.abs(dealt - expected) < 0.2, "daño " + dealt + ", esperado " + expected);
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "armas")
    public static void unknownIdsFallBackToSword(GameTestHelper h) {
        SaqueadorEntity e = h.spawn(ModEntities.SAQUEADOR.get(), new BlockPos(4, 2, 4));
        ItemStack stack = WeaponLoadout.create(e.getRandom(), List.of("tacz:no_existe"));
        e.gun().equip(stack, WeaponClass.PISTOLA, 3);
        h.assertTrue(e.getMainHandItem().is(Items.IRON_SWORD), "en la mano: " + e.getMainHandItem());
        h.assertTrue(!e.gun().hasGun(), "dice que tiene arma");
        h.succeed();
    }

    @GameTest(template = T, batch = "armas")
    public static void dropsGunOnDeathWhenChanceIsOne(GameTestHelper h) {
        SaqueadorEntity e = h.spawn(ModEntities.SAQUEADOR.get(), new BlockPos(4, 2, 4));
        equipGlock(h, e);
        AABB area = new AABB(h.absolutePos(new BlockPos(0, 0, 0)), h.absolutePos(new BlockPos(15, 3, 15)));
        e.dropGunOnDeath(0.0);
        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "soltó el arma con 0 %");
        e.dropGunOnDeath(1.0);
        List<ItemEntity> items = h.getLevel().getEntitiesOfClass(ItemEntity.class, area);
        h.assertTrue(items.size() == 1, "objetos soltados: " + items.size());
        ItemStack dropped = items.get(0).getItem();
        IGun g = IGun.getIGunOrNull(dropped);
        h.assertTrue(g != null, "soltó " + dropped);
        h.assertTrue(g.getCurrentAmmoCount(dropped) <= e.gun().magSize() / 3,
                "munición del arma soltada " + g.getCurrentAmmoCount(dropped));
        h.succeed();
    }

    @GameTest(template = T, batch = "disparo", timeoutTicks = 200)
    public static void shootsAtMockPlayer(GameTestHelper h) {
        day(h);
        SaqueadorEntity e = frozen(h, new BlockPos(2, 2, 2));
        equipGlock(h, e);
        ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 10));
        int start = e.gun().currentAmmo();
        AtomicBoolean success = new AtomicBoolean();
        for (int t = 2; t <= 120; t += 2) {
            h.runAfterDelay(t, () -> {
                if (e.gun().tryShoot(p, 0F) == ShootResult.SUCCESS) {
                    success.set(true);
                }
            });
        }
        h.runAfterDelay(140, () -> {
            removePlayer(h, p);
            h.assertTrue(success.get(), "ningún disparo salió");
            h.assertTrue(e.gun().currentAmmo() < start || e.gun().isReloading(), "no gastó munición");
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "armas", timeoutTicks = 200)
    public static void reloadsAfterEmpty(GameTestHelper h) {
        SaqueadorEntity e = frozen(h, new BlockPos(4, 2, 4));
        equipGlock(h, e);
        IGun g = IGun.getIGunOrNull(e.getMainHandItem());
        h.assertTrue(g != null, "sin arma");
        g.setCurrentAmmoCount(e.getMainHandItem(), 0);
        Zombie dummy = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(dummy != null, "sin zombi");
        dummy.moveTo(h.absoluteVec(new Vec3(4, 2, 10)));
        ShootResult r = e.gun().tryShoot(dummy, 0F);
        h.assertTrue(r == ShootResult.NO_AMMO, "resultado " + r);
        h.assertTrue(e.gun().isReloading(), "no empezó a recargar");
        h.succeedWhen(() -> {
            h.assertTrue(!e.gun().isReloading(), "sigue recargando");
            h.assertTrue(e.gun().currentAmmo() == e.gun().magSize(), "munición " + e.gun().currentAmmo());
            h.assertTrue(e.gun().magazines() == 2, "cargadores " + e.gun().magazines());
        });
    }

    // ---------- Tarea 6: percepción y comportamiento ----------

    @GameTest(template = T, batch = "zona_protegida", timeoutTicks = 200)
    public static void protectedPlayerIsNotATarget(GameTestHelper h) {
        // Igual que seesPlayerInFront, pero el jugador está en una zona protegida: no cuenta.
        day(h);
        SaqueadorEntity e = frozen(h, new BlockPos(2, 2, 2));
        lightUp(h, new BlockPos(2, 2, 12));
        ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 12));
        double cx = p.getX();
        double cz = p.getZ();
        com.saqueadores.api.ProtectedAreas.register("prueba_zona",
                (lvl, x, y, z) -> (x - cx) * (x - cx) + (z - cz) * (z - cz) <= 9);
        h.runAfterDelay(120, () -> {
            com.saqueadores.api.ProtectedAreas.unregister("prueba_zona");
            removePlayer(h, p);
            h.assertTrue(e.state() == AwarenessState.TRANQUILO, "estado " + e.state());
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "vista_frente", timeoutTicks = 200)
    public static void seesPlayerInFront(GameTestHelper h) {
        day(h);
        SaqueadorEntity e = frozen(h, new BlockPos(2, 2, 2));
        lightUp(h, new BlockPos(2, 2, 12));
        ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 12));
        h.runAfterDelay(120, () -> {
            String info = sight(h, e, p);
            removePlayer(h, p);
            h.assertTrue(e.state() == AwarenessState.ALERTA, "estado " + e.state() + info);
            h.assertTrue(e.awareness().target().map(p.getUUID()::equals).orElse(false), "objetivo equivocado");
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "indicador", timeoutTicks = 220)
    public static void indicatorQuestionThenExclamationThenNothing(GameTestHelper h) {
        day(h);
        SaqueadorEntity e = frozen(h, new BlockPos(2, 2, 2));
        lightUp(h, new BlockPos(2, 2, 12));
        ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 12));
        AtomicBoolean question = new AtomicBoolean();
        AtomicBoolean exclaim = new AtomicBoolean();
        h.onEachTick(() -> {
            com.saqueadores.awareness.Indicator i = e.indicatorSentTo(p.getUUID());
            if (i.kind() == com.saqueadores.awareness.Indicator.Kind.SOSPECHA && i.fill() > 0) {
                question.set(true);
            }
            if (i.kind() == com.saqueadores.awareness.Indicator.Kind.ALERTA) {
                exclaim.set(true);
            }
        });
        h.runAfterDelay(180, () -> {
            com.saqueadores.awareness.Indicator last = e.indicatorSentTo(p.getUUID());
            boolean packet = receivedModPacket(p);
            String info = sight(h, e, p);
            removePlayer(h, p);
            h.assertTrue(question.get(), "nunca mostró el ?" + info);
            h.assertTrue(exclaim.get(), "nunca mostró el !" + info);
            h.assertTrue(e.state() == AwarenessState.ALERTA, "estado " + e.state() + info);
            h.assertTrue(last.kind() == com.saqueadores.awareness.Indicator.Kind.NONE,
                    "en combate no debería haber indicador: " + last);
            h.assertTrue(packet, "el jugador no recibió ningún paquete del mod");
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "vista_pared", timeoutTicks = 200)
    public static void wallBlocksSight(GameTestHelper h) {
        day(h);
        SaqueadorEntity e = frozen(h, new BlockPos(8, 2, 4));
        ServerPlayer p = survivalPlayer(h, new BlockPos(8, 2, 12));
        h.runAfterDelay(100, () -> {
            removePlayer(h, p);
            h.assertTrue(e.state() == AwarenessState.TRANQUILO, "estado " + e.state());
            h.assertTrue(e.awareness().suspicion(p.getUUID()) == 0, "sospecha " + e.awareness().suspicion(p.getUUID()));
            h.assertTrue(e.indicatorSentTo(p.getUUID()).kind() == com.saqueadores.awareness.Indicator.Kind.NONE,
                    "detrás de la pared no tiene que haber indicador");
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "vista_espalda", timeoutTicks = 200)
    public static void behindIsUnseen(GameTestHelper h) {
        day(h);
        SaqueadorEntity e = frozen(h, new BlockPos(2, 2, 9));
        ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 3));
        h.runAfterDelay(60, () -> {
            removePlayer(h, p);
            h.assertTrue(e.state() == AwarenessState.TRANQUILO, "estado " + e.state());
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "vista_creativo", timeoutTicks = 200)
    public static void creativeIgnored(GameTestHelper h) {
        day(h);
        SaqueadorEntity e = frozen(h, new BlockPos(2, 2, 2));
        ServerPlayer p = testPlayer(h, new BlockPos(2, 2, 12), true);
        h.assertTrue(!Perception.isValidTarget(p), "el jugador creativo cuenta como objetivo");
        h.runAfterDelay(100, () -> {
            removePlayer(h, p);
            h.assertTrue(e.state() == AwarenessState.TRANQUILO, "estado " + e.state());
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "olvido", timeoutTicks = 200)
    public static void removedPlayerForgotten(GameTestHelper h) {
        SaqueadorEntity e = frozen(h, new BlockPos(2, 2, 2));
        ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 12));
        e.awareness().hit(p.getUUID(), Perception.vec(p.position()));
        h.runAfterDelay(10, () -> removePlayer(h, p));
        // Solo importa el jugador que se fue: un saqueador de una prueba vecina puede avisarle de otro (aviso de grupo).
        h.succeedWhen(() -> {
            h.assertTrue(e.awareness().target().map(id -> !id.equals(p.getUUID())).orElse(true),
                    "sigue con el jugador que se fue como objetivo");
            h.assertTrue(e.awareness().stateFor(p.getUUID()) != AwarenessState.ALERTA,
                    "sigue en alerta con el jugador que se fue");
        });
    }

    @GameTest(template = T, batch = "ruido", timeoutTicks = 100)
    public static void gunshotNoiseMakesSospecha(GameTestHelper h) {
        SaqueadorEntity e = frozen(h, new BlockPos(4, 2, 4));
        Zombie shooter = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(shooter != null, "sin tirador");
        Vec3 far = h.absoluteVec(new Vec3(4, 2, 44));
        shooter.moveTo(far);
        ItemStack gun = WeaponLoadout.create(e.getRandom(), GLOCK);
        MinecraftForge.EVENT_BUS.post(new GunShootEvent(shooter, gun, LogicalSide.SERVER));
        h.succeedWhen(() -> {
            h.assertTrue(e.state() == AwarenessState.SOSPECHA, "estado " + e.state());
            h.assertTrue(e.awareness().target().isEmpty(), "tiene objetivo");
            h.assertTrue(e.awareness().pointOfInterest().map(v -> Math.abs(v.z() - far.z) < 1).orElse(false),
                    "lugar a revisar: " + e.awareness().pointOfInterest());
        });
    }

    @GameTest(template = T, batch = "combate", timeoutTicks = 400)
    public static void alertaShootsTarget(GameTestHelper h) {
        day(h);
        SaqueadorEntity e = h.spawn(ModEntities.SAQUEADOR.get(), new BlockPos(2, 2, 2));
        equipGlock(h, e);
        ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 10));
        float start = p.getHealth();
        e.awareness().hit(p.getUUID(), Perception.vec(p.position()));
        h.succeedWhen(() -> {
            h.assertTrue(p.getHealth() < start || !p.isAlive(), "vida del jugador " + p.getHealth()
                    + ", estado " + e.state() + ", enemigo " + e.currentEnemy()
                    + ", ve " + (e.currentEnemy() != null && e.getSensing().hasLineOfSight(e.currentEnemy()))
                    + ", disparos " + e.gun().shotsFired() + ", último " + e.gun().lastResult()
                    + ", munición " + e.gun().currentAmmo() + "+" + e.gun().magazines()
                    + ", dificultad " + h.getLevel().getDifficulty()
                    + ", invulnerable " + p.isInvulnerable() + "/" + p.getAbilities().invulnerable + sight(h, e, p));
            removePlayer(h, p);
        });
    }

    // ---------- Etapa 2a: voces y daño ----------

    @GameTest(template = T, batch = "voz_contacto", timeoutTicks = 100)
    public static void alertaSaysContacto(GameTestHelper h) {
        SaqueadorEntity e = frozen(h, new BlockPos(2, 2, 2));
        ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 12));
        e.awareness().hit(p.getUUID(), Perception.vec(p.position()));
        h.succeedWhen(() -> {
            h.assertTrue(e.voice().lastSituation().orElse(null) == com.saqueadores.voice.Situation.CONTACTO,
                    "dijo " + e.voice().lastSituation());
            removePlayer(h, p);
        });
    }

    @GameTest(template = T, batch = "voces")
    public static void voiceCooldownBlocksRepeat(GameTestHelper h) {
        SaqueadorEntity e = frozen(h, new BlockPos(4, 2, 4));
        h.assertTrue(e.voice().say(com.saqueadores.voice.Situation.CONTACTO), "no sonó la primera vez");
        h.assertTrue(!e.voice().say(com.saqueadores.voice.Situation.CONTACTO), "sonó dos veces seguidas");
        h.assertTrue(e.voice().timesSaid(com.saqueadores.voice.Situation.CONTACTO) == 1,
                "veces " + e.voice().timesSaid(com.saqueadores.voice.Situation.CONTACTO));
        h.succeed();
    }

    @GameTest(template = T, batch = "voces")
    public static void contactoCutsThroughOtherLines(GameTestHelper h) {
        // Si el paquete de voces no tiene audios de sospecha o charla, esas frases no se oyen; igual no pueden
        // tapar el grito de contacto, que es la frase importante.
        SaqueadorEntity e = frozen(h, new BlockPos(4, 2, 4));
        h.assertTrue(e.voice().say(com.saqueadores.voice.Situation.SOSPECHA), "no dijo sospecha");
        h.assertTrue(e.voice().say(com.saqueadores.voice.Situation.CONTACTO), "la sospecha tapó el contacto");
        h.succeed();
    }

    @GameTest(template = T, batch = "voces")
    public static void onlyOneContactoPerGroup(GameTestHelper h) {
        SaqueadorEntity a = frozen(h, new BlockPos(4, 2, 4));
        SaqueadorEntity b = frozen(h, new BlockPos(7, 2, 4));
        h.assertTrue(a.voice().say(com.saqueadores.voice.Situation.CONTACTO), "el primero no gritó");
        h.assertTrue(!b.voice().say(com.saqueadores.voice.Situation.CONTACTO), "gritaron los dos a la vez");
        h.succeed();
    }

    @GameTest(template = T, batch = "muerte")
    public static void deathSaysMuerteNotHerido(GameTestHelper h) {
        SaqueadorEntity e = frozen(h, new BlockPos(4, 2, 4));
        e.hurt(h.getLevel().damageSources().generic(), 1000F);
        h.assertTrue(e.voice().timesSaid(com.saqueadores.voice.Situation.MUERTE) == 1,
                "muerte " + e.voice().timesSaid(com.saqueadores.voice.Situation.MUERTE));
        h.assertTrue(e.voice().timesSaid(com.saqueadores.voice.Situation.HERIDO) == 0, "dijo herido al morir");
        h.succeed();
    }

    @GameTest(template = T, batch = "voces")
    public static void saqueadorShotDamageHalved(GameTestHelper h) {
        SaqueadorEntity e = frozen(h, new BlockPos(4, 2, 4));
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(8, 2, 4));
        net.minecraft.world.damagesource.DamageSource src = h.getLevel().damageSources().generic();
        com.tacz.guns.api.event.common.EntityHurtByGunEvent.Pre byRaider =
                new com.tacz.guns.api.event.common.EntityHurtByGunEvent.Pre(z, z, e,
                        new net.minecraft.resources.ResourceLocation("tacz", "glock_17"),
                        new net.minecraft.resources.ResourceLocation("tacz", "glock_17"), 10F,
                        org.apache.commons.lang3.tuple.Pair.of(src, src), true, 2.5F, LogicalSide.SERVER);
        MinecraftForge.EVENT_BUS.post(byRaider);
        h.assertTrue(Math.abs(byRaider.getBaseAmount() - 5F) < 1e-4, "daño base " + byRaider.getBaseAmount());
        h.assertTrue(Math.abs(byRaider.getHeadshotMultiplier() - 1.5F) < 1e-4,
                "multiplicador de cabeza " + byRaider.getHeadshotMultiplier());
        com.tacz.guns.api.event.common.EntityHurtByGunEvent.Pre byZombie =
                new com.tacz.guns.api.event.common.EntityHurtByGunEvent.Pre(z, e, z,
                        new net.minecraft.resources.ResourceLocation("tacz", "glock_17"),
                        new net.minecraft.resources.ResourceLocation("tacz", "glock_17"), 10F,
                        org.apache.commons.lang3.tuple.Pair.of(src, src), true, 2.5F, LogicalSide.SERVER);
        MinecraftForge.EVENT_BUS.post(byZombie);
        h.assertTrue(Math.abs(byZombie.getBaseAmount() - 10F) < 1e-4, "cambió el daño de otro tirador");
        h.succeed();
    }

    // ---------- Mochila con botín ----------

    @GameTest(template = T, batch = "mochila")
    public static void backpackLootHasAmmoAndCommonItems(GameTestHelper h) {
        SaqueadorEntity e = frozen(h, new BlockPos(4, 2, 4));
        equipGlock(h, e);
        List<ItemStack> loot = com.saqueadores.loot.BackpackLoot.generate(h.getLevel(), e);
        long ammo = loot.stream().filter(s -> {
            net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem());
            return id != null && id.getNamespace().equals("tacz") && id.getPath().equals("ammo");
        }).mapToInt(ItemStack::getCount).sum();
        long common = loot.stream().filter(s -> {
            net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem());
            return id != null && id.getNamespace().equals("minecraft");
        }).count();
        h.assertTrue(ammo >= e.gun().magSize(), "balas: " + ammo + " de " + loot);
        h.assertTrue(common >= 2, "cosas comunes: " + common + " de " + loot);
        h.succeed();
    }

    @GameTest(template = T, batch = "mochila")
    public static void backpackOnlyWithSophisticatedBackpacks(GameTestHelper h) {
        boolean installed = net.minecraftforge.fml.ModList.get().isLoaded("sophisticatedbackpacks");
        ItemStack back = com.saqueadores.loot.BackpackLoot.createBackpack(h.getLevel().random);
        h.assertTrue(back.isEmpty() != installed, "mochila " + back + " con Sophisticated Backpacks instalado: " + installed);
        h.succeed();
    }

    // ---------- Etapa 3: grupos y patrullas ----------

    private static List<BlockPos> abs(GameTestHelper h, BlockPos... rel) {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (BlockPos r : rel) {
            out.add(h.absolutePos(r));
        }
        return out;
    }

    private static void endGroup(GameTestHelper h, List<SaqueadorEntity> group) {
        if (!group.isEmpty() && group.get(0).groupId() != null) {
            com.saqueadores.patrol.PatrolData.get(h.getLevel()).remove(group.get(0).groupId());
        }
        group.forEach(SaqueadorEntity::discard);
    }

    @GameTest(template = T, batch = "grupo_aviso", timeoutTicks = 200)
    public static void alertWarnsNearbyAllies(GameTestHelper h) {
        day(h);
        SaqueadorEntity a = frozen(h, new BlockPos(2, 2, 2));
        SaqueadorEntity b = frozen(h, new BlockPos(13, 2, 4));
        b.setYRot(180F);
        b.setYBodyRot(180F);
        b.setYHeadRot(180F);
        lightUp(h, new BlockPos(2, 2, 12));
        ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 12));
        h.runAfterDelay(120, () -> {
            String info = sight(h, a, p);
            removePlayer(h, p);
            h.assertTrue(a.state() == AwarenessState.ALERTA, "el que ve: " + a.state() + info);
            h.assertTrue(b.state() == AwarenessState.ALERTA, "el avisado: " + b.state());
            h.assertTrue(b.awareness().target().map(p.getUUID()::equals).orElse(false), "el avisado no sabe a quién");
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "grupo_caido", timeoutTicks = 100)
    public static void deadAllyMakesSospecha(GameTestHelper h) {
        SaqueadorEntity a = frozen(h, new BlockPos(2, 2, 2));
        SaqueadorEntity b = frozen(h, new BlockPos(2, 2, 10));
        b.setYRot(180F);
        b.setYBodyRot(180F);
        b.setYHeadRot(180F);
        h.runAfterDelay(5, a::kill);
        h.runAfterDelay(30, () -> {
            h.assertTrue(b.state() == AwarenessState.SOSPECHA, "estado " + b.state());
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "patrulla_crear")
    public static void groupHasOneLeaderAndIsRegistered(GameTestHelper h) {
        List<SaqueadorEntity> g = com.saqueadores.patrol.PatrolSpawner.spawnGroupAt(h.getLevel(),
                abs(h, new BlockPos(3, 2, 3), new BlockPos(5, 2, 3), new BlockPos(7, 2, 3)), true,
                net.minecraft.world.entity.MobSpawnType.EVENT);
        UUID id = g.isEmpty() ? null : g.get(0).groupId();
        int alive = id == null ? 0 : com.saqueadores.patrol.PatrolData.get(h.getLevel()).registry().alive(id);
        long leaders = g.stream().filter(SaqueadorEntity::isLeader).count();
        boolean same = g.stream().allMatch(e -> id != null && id.equals(e.groupId()) && e.isPatrol());
        CompoundTag tag = new CompoundTag();
        if (g.size() > 1) {
            g.get(1).saveWithoutId(tag);
        }
        endGroup(h, g);
        h.assertTrue(g.size() == 3, "aparecieron " + g.size());
        h.assertTrue(leaders == 1, "líderes " + leaders);
        h.assertTrue(same, "no comparten grupo");
        h.assertTrue(alive == 3, "registro: " + alive);
        h.assertTrue(tag.hasUUID("Grupo") && tag.getBoolean("Patrulla") && !tag.getBoolean("Lider"), "NBT " + tag);
        h.succeed();
    }

    @GameTest(template = T, batch = "patrulla_seguir", timeoutTicks = 300)
    public static void followerCatchesUpWithLeader(GameTestHelper h) {
        List<SaqueadorEntity> g = com.saqueadores.patrol.PatrolSpawner.spawnGroupAt(h.getLevel(),
                abs(h, new BlockPos(2, 2, 13), new BlockPos(2, 2, 3)), false,
                net.minecraft.world.entity.MobSpawnType.EVENT);
        h.assertTrue(g.size() == 2, "aparecieron " + g.size());
        SaqueadorEntity leader = g.get(0);
        SaqueadorEntity follower = g.get(1);
        leader.setFrozenForTest(true);
        h.succeedWhen(() -> {
            double d = follower.distanceTo(leader);
            h.assertTrue(d < 7, "distancia al líder " + Math.round(d) + ", estado " + follower.state()
                    + ", ve al líder " + (follower.groupLeader() != null));
            endGroup(h, g);
        });
    }

    @GameTest(template = T, batch = "patrulla_lider", timeoutTicks = 200)
    public static void newLeaderWhenLeaderDies(GameTestHelper h) {
        List<SaqueadorEntity> g = com.saqueadores.patrol.PatrolSpawner.spawnGroupAt(h.getLevel(),
                abs(h, new BlockPos(3, 2, 3), new BlockPos(5, 2, 3), new BlockPos(3, 2, 5)), true,
                net.minecraft.world.entity.MobSpawnType.EVENT);
        h.assertTrue(g.size() == 3, "aparecieron " + g.size());
        g.forEach(e -> e.setFrozenForTest(true));
        UUID id = g.get(0).groupId();
        g.get(0).kill();
        h.succeedWhen(() -> {
            long leaders = g.stream().filter(e -> e.isAlive() && e.isLeader()).count();
            int alive = com.saqueadores.patrol.PatrolData.get(h.getLevel()).registry().alive(id);
            h.assertTrue(leaders == 1, "líderes vivos " + leaders);
            h.assertTrue(alive == 2, "registro " + alive);
            endGroup(h, g);
        });
    }

    @GameTest(template = T, batch = "patrulla_fin")
    public static void forgottenPatrolDisappears(GameTestHelper h) {
        List<SaqueadorEntity> g = com.saqueadores.patrol.PatrolSpawner.spawnGroupAt(h.getLevel(),
                abs(h, new BlockPos(3, 2, 3), new BlockPos(5, 2, 3)), true,
                net.minecraft.world.entity.MobSpawnType.EVENT);
        h.assertTrue(g.size() == 2, "aparecieron " + g.size());
        UUID id = g.get(0).groupId();
        com.saqueadores.patrol.PatrolData data = com.saqueadores.patrol.PatrolData.get(h.getLevel());
        long now = com.saqueadores.patrol.PatrolData.now(h.getLevel());
        data.setLastContact(id, now - com.saqueadores.patrol.PatrolSpawner.despawnTicks() - 20);
        g.forEach(SaqueadorEntity::checkPatrol);
        boolean gone = g.stream().allMatch(SaqueadorEntity::isRemoved);
        boolean inRegistry = data.registry().contains(id);
        endGroup(h, g);
        h.assertTrue(gone, "siguen en el mundo");
        h.assertFalse(inRegistry, "sigue en el registro");
        h.succeed();
    }

    // ---------- Sonidos del jugador herido ----------

    @GameTest(template = T, batch = "jugador_sonidos", timeoutTicks = 200)
    public static void injuredPlayerGroansAndSighsWhenHealed(GameTestHelper h) {
        ServerPlayer p = survivalPlayer(h, new BlockPos(4, 2, 4));
        h.runAfterDelay(5, () -> {
            receivedSound(p, "nada");
            p.setHealth(4F);
        });
        h.runAfterDelay(60, () -> {
            boolean low = receivedModPacket(p);
            p.setHealth(p.getMaxHealth());
            if (!low) {
                removePlayer(h, p);
            }
            h.assertTrue(low, "con poca vida no se avisó al cliente");
        });
        h.runAfterDelay(85, () -> {
            boolean healed = receivedSound(p, "voz.jugador_curado");
            removePlayer(h, p);
            h.assertTrue(healed, "al curarse no sonó el alivio");
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "jugador_vida")
    public static void healthCommandSetsPercent(GameTestHelper h) {
        ServerPlayer p = survivalPlayer(h, new BlockPos(4, 2, 4));
        com.saqueadores.player.PlayerSounds.setHealthPercent(p, 25);
        float health = p.getHealth();
        float max = p.getMaxHealth();
        removePlayer(h, p);
        h.assertTrue(Math.abs(health - max * 0.25F) < 0.01F, "vida " + health + " de " + max);
        h.succeed();
    }

    // ---------- Etapa 4: campamentos ----------
    // En las pruebas la plantilla queda un bloque más arriba (y del archivo + 1).

    private static List<SaqueadorEntity> campMembers(GameTestHelper h, BlockPos core) {
        return h.getLevel().getEntitiesOfClass(SaqueadorEntity.class, new AABB(core).inflate(48),
                e -> e.isAlive() && core.equals(e.campPos()));
    }

    private static com.saqueadores.camp.CampRegistry.Camp camp(GameTestHelper h, BlockPos core) {
        return com.saqueadores.camp.CampData.get(h.getLevel()).registry()
                .get(com.saqueadores.camp.CampData.key(h.getLevel(), core));
    }

    private static void emptyAndAge(GameTestHelper h, BlockPos core) {
        campMembers(h, core).forEach(SaqueadorEntity::kill);
        com.saqueadores.camp.CampData data = com.saqueadores.camp.CampData.get(h.getLevel());
        long now = com.saqueadores.camp.CampData.now(h.getLevel());
        data.setEmptySince(com.saqueadores.camp.CampData.key(h.getLevel(), core),
                now - 15 * com.saqueadores.camp.CampRules.DAY_TICKS);
    }

    private static com.saqueadores.block.CampCoreBlockEntity coreEntity(GameTestHelper h, BlockPos core) {
        return (com.saqueadores.block.CampCoreBlockEntity) h.getLevel().getBlockEntity(core);
    }

    @GameTest(template = "campamento/casa_barricada", batch = "campamento_gente", timeoutTicks = 200)
    public static void campSpawnsPeopleAndRecordsChests(GameTestHelper h) {
        BlockPos core = h.absolutePos(new BlockPos(8, 1, 12));
        h.succeedWhen(() -> {
            com.saqueadores.camp.CampRegistry.Camp c = camp(h, core);
            h.assertTrue(c != null && c.initialized, "el campamento no se inició");
            List<SaqueadorEntity> members = campMembers(h, core);
            h.assertTrue(c.alive >= 3 && c.alive <= 6, "con vida según el registro: " + c.alive);
            h.assertTrue(members.size() == c.alive, "en el mundo " + members.size() + ", registro " + c.alive);
            h.assertTrue(members.stream().anyMatch(e -> e.campRole() == com.saqueadores.camp.CampRole.GUARDIA)
                    && members.stream().anyMatch(e -> e.campRole() == com.saqueadores.camp.CampRole.SENTADO),
                    "faltan guardias o sentados");
            h.assertTrue(c.chests.size() == 4, "cofres y barriles anotados: " + c.chests.size());
            members.forEach(SaqueadorEntity::discard);
        });
    }

    @GameTest(template = "campamento/control_ruta", batch = "campamento_reaparece", timeoutTicks = 200)
    public static void emptyCampRespawnsAfterDaysAndRefillsChests(GameTestHelper h) {
        BlockPos core = h.absolutePos(new BlockPos(8, 1, 13));
        h.runAfterDelay(40, () -> {
            com.saqueadores.camp.CampRegistry.Camp c = camp(h, core);
            h.assertTrue(c != null && c.initialized, "el campamento no se inició");
            List<Long> chests = List.copyOf(c.chests);
            for (long l : chests) {
                if (h.getLevel().getBlockEntity(BlockPos.of(l))
                        instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity box) {
                    box.setLootTable(null, 0L);
                    box.clearContent();
                }
            }
            emptyAndAge(h, core);
            h.assertTrue(c.alive == 0, "siguen con vida: " + c.alive);
            h.assertFalse(com.saqueadores.camp.CampManager.hasBed(h.getLevel(), core), "encontró una cama que no hay");
            // La decisión (días, jugadores cerca, cama, reclamo) está en CampRulesTest; acá se prueba la reaparición.
            com.saqueadores.camp.CampManager.repopulate(h.getLevel(), core);
            h.assertTrue(c.alive >= 3, "no volvió la gente: " + c.alive);
            h.assertTrue(c.emptySince == -1, "sigue figurando vacío");
            for (long l : chests) {
                var be = h.getLevel().getBlockEntity(BlockPos.of(l));
                h.assertTrue(be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity
                        && be.saveWithoutMetadata().contains("LootTable"), "cofre sin recargar en " + BlockPos.of(l));
            }
            campMembers(h, core).forEach(SaqueadorEntity::discard);
            h.succeed();
        });
    }

    @GameTest(template = "campamento/estacion_servicio", batch = "campamento_cama", timeoutTicks = 200)
    public static void bedInCampStopsRespawn(GameTestHelper h) {
        BlockPos core = h.absolutePos(new BlockPos(8, 1, 13));
        h.runAfterDelay(40, () -> {
            com.saqueadores.camp.CampRegistry.Camp c = camp(h, core);
            h.assertTrue(c != null && c.initialized, "el campamento no se inició");
            h.assertFalse(com.saqueadores.camp.CampManager.hasBed(h.getLevel(), core), "encontró una cama que no hay");
            h.setBlock(new BlockPos(3, 2, 7), net.minecraft.world.level.block.Blocks.RED_BED);
            h.assertTrue(com.saqueadores.camp.CampManager.hasBed(h.getLevel(), core), "no ve la cama del jugador");
            emptyAndAge(h, core);
            com.saqueadores.camp.CampManager.check(h.getLevel(), core, coreEntity(h, core));
            h.assertTrue(c.alive == 0, "volvió la gente con una cama en el campamento: " + c.alive);
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "campamento_botin")
    public static void campLootHasItemsAndSometimesGuns(GameTestHelper h) {
        net.minecraft.world.level.storage.loot.LootTable table = h.getLevel().getServer().getLootData()
                .getLootTable(com.saqueadores.camp.CampManager.LOOT);
        boolean gun = false;
        for (int i = 0; i < 40; i++) {
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                            Vec3.atCenterOf(h.absolutePos(new BlockPos(4, 2, 4))))
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            List<ItemStack> items = table.getRandomItems(params);
            h.assertTrue(!items.isEmpty(), "cofre vacío");
            gun |= items.stream().anyMatch(st -> com.tacz.guns.api.item.IGun.getIGunOrNull(st) != null);
        }
        h.assertTrue(gun, "en 40 cofres no salió ningún arma");
        h.succeed();
    }

    @GameTest(template = T, batch = "campamento_registro")
    public static void campStructureIsRegistered(GameTestHelper h) {
        boolean structure = h.getLevel().registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .containsKey(new net.minecraft.resources.ResourceLocation(SaqueadoresMod.MOD_ID, "campamento"));
        h.assertTrue(structure, "la estructura saqueadores:campamento no está registrada");
        for (String type : com.saqueadores.command.SaqueadorCommand.CAMP_TYPES) {
            h.assertTrue(h.getLevel().getStructureManager().get(new net.minecraft.resources.ResourceLocation(
                    SaqueadoresMod.MOD_ID, "campamento/" + type)).isPresent(), "falta la plantilla " + type);
        }
        h.succeed();
    }

    private static final java.util.concurrent.atomic.AtomicReference<com.saqueadores.api.CampClearedEvent> LAST_CLEARED =
            new java.util.concurrent.atomic.AtomicReference<>();
    private static final java.util.concurrent.atomic.AtomicBoolean CLEARED_LISTENER = new java.util.concurrent.atomic.AtomicBoolean();

    @GameTest(template = "campamento/casa_barricada", batch = "campamento_vaciado", timeoutTicks = 200)
    public static void campClearedEventNamesTheKillers(GameTestHelper h) {
        if (CLEARED_LISTENER.compareAndSet(false, true)) {
            MinecraftForge.EVENT_BUS.addListener((com.saqueadores.api.CampClearedEvent e) -> LAST_CLEARED.set(e));
        }
        LAST_CLEARED.set(null);
        BlockPos core = h.absolutePos(new BlockPos(8, 1, 12));
        h.runAfterDelay(40, () -> {
            com.saqueadores.camp.CampRegistry.Camp c = camp(h, core);
            h.assertTrue(c != null && c.initialized && c.alive > 0, "el campamento no se inició");
            h.assertTrue(com.saqueadores.api.Camps.populated(h.getLevel()).contains(core), "no figura como poblado");
            ServerPlayer p = survivalPlayer(h, new BlockPos(2, 2, 2));
            for (SaqueadorEntity e : campMembers(h, core)) {
                e.hurt(h.getLevel().damageSources().playerAttack(p), 1000F);
            }
            com.saqueadores.api.CampClearedEvent ev = LAST_CLEARED.get();
            boolean stillListed = com.saqueadores.api.Camps.populated(h.getLevel()).contains(core);
            removePlayer(h, p);
            h.assertTrue(ev != null, "no se publicó el evento");
            h.assertTrue(core.equals(ev.core()), "núcleo " + ev.core());
            h.assertTrue(ev.players().contains(p.getUUID()), "no figura el jugador que lo vació");
            h.assertTrue(!stillListed, "sigue figurando como poblado");
            h.succeed();
        });
    }
}
