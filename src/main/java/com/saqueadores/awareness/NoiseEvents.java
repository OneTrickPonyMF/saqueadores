package com.saqueadores.awareness;

import com.saqueadores.SaqueadoresConfig;
import com.saqueadores.entity.SaqueadorEntity;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

/** Ruidos del mundo que oyen los saqueadores: disparos de TACZ y vidrios rotos. */
public final class NoiseEvents {
    private NoiseEvents() {}

    @SubscribeEvent
    public static void onGunShoot(GunShootEvent event) {
        if (event.getLogicalSide() != LogicalSide.SERVER) {
            return;
        }
        LivingEntity shooter = event.getShooter();
        if (shooter == null || shooter instanceof SaqueadorEntity) {
            return;
        }
        SaqueadoresConfig.Common cfg = SaqueadoresConfig.COMMON;
        int radius = isSuppressed(event.getGunItemStack()) ? cfg.hearingSuppressed.get() : cfg.hearingGunshot.get();
        notifyNearby(shooter.level(), shooter.position(), radius);
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide()) {
            return;
        }
        if (event.getState().is(Tags.Blocks.GLASS) || event.getState().is(Tags.Blocks.GLASS_PANES)) {
            notifyNearby(level, Vec3.atCenterOf(event.getPos()), SaqueadoresConfig.COMMON.hearingGlass.get());
        }
    }

    /** Arma con silenciador: el accesorio de boca (instalado o de fábrica) se llama "silencer" o "suppressor". */
    public static boolean isSuppressed(ItemStack gun) {
        IGun g = IGun.getIGunOrNull(gun);
        if (g == null) {
            return false;
        }
        return looksSuppressed(g.getAttachmentId(gun, AttachmentType.MUZZLE))
                || looksSuppressed(g.getBuiltInAttachmentId(gun, AttachmentType.MUZZLE));
    }

    private static boolean looksSuppressed(ResourceLocation id) {
        if (id == null) {
            return false;
        }
        String path = id.getPath();
        return path.contains("silencer") || path.contains("suppressor");
    }

    public static void notifyNearby(Level level, Vec3 pos, int radius) {
        if (radius <= 0) {
            return;
        }
        double r2 = (double) radius * radius;
        for (SaqueadorEntity e : level.getEntitiesOfClass(SaqueadorEntity.class, new AABB(pos, pos).inflate(radius))) {
            if (e.position().distanceToSqr(pos) <= r2) {
                e.awareness().hear(Perception.vec(pos));
            }
        }
    }
}
