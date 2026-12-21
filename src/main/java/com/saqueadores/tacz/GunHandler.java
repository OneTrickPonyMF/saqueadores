package com.saqueadores.tacz;

import com.saqueadores.entity.SaqueadorEntity;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.index.CommonGunIndex;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Maneja el arma de TACZ del saqueador. Dispara con la interfaz de TACZ ({@link IGunOperator}); la recarga es propia,
 * porque la de TACZ busca munición en el inventario de un jugador.
 */
public final class GunHandler {
    private static final int FALLBACK_RELOAD_TICKS = 50;

    private final SaqueadorEntity owner;
    private int magazines;
    private int reloadTicksLeft = -1;
    private boolean drawn;
    private WeaponClass weaponClass = WeaponClass.PISTOLA;
    private int shotsFired;
    private ShootResult lastResult = ShootResult.UNKNOWN_FAIL;

    public GunHandler(SaqueadorEntity owner) {
        this.owner = owner;
    }

    public void equip(ItemStack gun, WeaponClass c, int magazines) {
        owner.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, gun);
        this.weaponClass = c;
        this.magazines = magazines;
        this.drawn = false;
        this.reloadTicksLeft = -1;
    }

    public ItemStack stack() {
        return owner.getMainHandItem();
    }

    public boolean hasGun() {
        return IGun.getIGunOrNull(stack()) != null;
    }

    public WeaponClass weaponClass() {
        return weaponClass;
    }

    public int magazines() {
        return magazines;
    }

    public boolean isReloading() {
        return reloadTicksLeft >= 0;
    }

    public boolean isOutOfAmmo() {
        return hasGun() && magazines <= 0 && currentAmmo() <= 0 && !isReloading();
    }

    public int currentAmmo() {
        IGun g = IGun.getIGunOrNull(stack());
        return g == null ? 0 : g.getCurrentAmmoCount(stack());
    }

    private Optional<CommonGunIndex> index() {
        IGun g = IGun.getIGunOrNull(stack());
        if (g == null) {
            return Optional.empty();
        }
        return TimelessAPI.getCommonGunIndex(g.getGunId(stack()));
    }

    public int magSize() {
        return index().map(i -> i.getGunData().getAmmoAmount()).orElse(0);
    }

    private int reloadTicks() {
        return index().map(i -> {
            try {
                float s = i.getGunData().getReloadData().getFeed().getEmptyTime();
                return s > 0 ? Math.round(s * 20) : FALLBACK_RELOAD_TICKS;
            } catch (RuntimeException e) {
                return FALLBACK_RELOAD_TICKS;
            }
        }).orElse(FALLBACK_RELOAD_TICKS);
    }

    /** Empieza la recarga si quedan cargadores y no está recargando ya. */
    public void startReload() {
        if (!hasGun() || isReloading() || magazines <= 0) {
            return;
        }
        reloadTicksLeft = reloadTicks();
        owner.onStartReload();
    }

    public void tick() {
        if (reloadTicksLeft > 0) {
            reloadTicksLeft--;
        } else if (reloadTicksLeft == 0) {
            reloadTicksLeft = -1;
            IGun g = IGun.getIGunOrNull(stack());
            if (g != null && magazines > 0) {
                g.setCurrentAmmoCount(stack(), magSize());
                g.setBulletInBarrel(stack(), true);
                magazines--;
            }
        }
    }

    /** Apunta al objetivo con algo de error y dispara con TACZ. */
    public ShootResult tryShoot(LivingEntity target, float inaccuracyDegrees) {
        if (!hasGun()) {
            return ShootResult.NOT_GUN;
        }
        if (isReloading()) {
            return ShootResult.IS_RELOADING;
        }
        if (currentAmmo() <= 0) {
            startReload();
            return ShootResult.NO_AMMO;
        }
        IGunOperator op = IGunOperator.fromLivingEntity(owner);
        if (!drawn) {
            op.draw(owner::getMainHandItem);
            drawn = true;
        }
        Vec3 from = owner.getEyePosition();
        Vec3 to = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ());
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, horiz) * (180.0 / Math.PI)));
        yaw += (owner.getRandom().nextFloat() * 2 - 1) * inaccuracyDegrees;
        pitch += (owner.getRandom().nextFloat() * 2 - 1) * inaccuracyDegrees;
        owner.setYRot(yaw);
        owner.setYHeadRot(yaw);
        owner.setXRot(pitch);
        final float fp = pitch;
        final float fy = yaw;
        ShootResult r = op.shoot(() -> fp, () -> fy);
        lastResult = r;
        if (r == ShootResult.SUCCESS) {
            shotsFired++;
        }
        switch (r) {
            case NOT_DRAW -> op.draw(owner::getMainHandItem);
            case NO_AMMO -> startReload();
            case NEED_BOLT -> op.bolt();
            default -> { }
        }
        return r;
    }

    /** Disparos que salieron (para pruebas y diagnóstico). */
    public int shotsFired() {
        return shotsFired;
    }

    public ShootResult lastResult() {
        return lastResult;
    }

    /** El saqueador cambió de arma o se cargó del disco: TACZ tiene que volver a sacarla. */
    public void markUndrawn() {
        drawn = false;
    }

    public void save(CompoundTag tag) {
        tag.putInt("Magazines", magazines);
        tag.putString("WeaponClass", weaponClass.name());
    }

    public void load(CompoundTag tag) {
        magazines = tag.getInt("Magazines");
        try {
            weaponClass = WeaponClass.valueOf(tag.getString("WeaponClass"));
        } catch (IllegalArgumentException e) {
            weaponClass = WeaponClass.PISTOLA;
        }
        drawn = false;
        reloadTicksLeft = -1;
    }
}
