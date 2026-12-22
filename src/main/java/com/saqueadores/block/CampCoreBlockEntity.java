package com.saqueadores.block;

import com.saqueadores.camp.CampManager;
import com.saqueadores.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Cada 5 s (solo con la zona activa) le pide a {@link CampManager} que revise el campamento. */
public class CampCoreBlockEntity extends BlockEntity {
    public static final int CHECK_TICKS = 100;
    private String type = "campamento";
    private int timer = CHECK_TICKS - 20;
    /** Revisiones seguidas sin ver a nadie del campamento cerca. */
    public int misses;

    public CampCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CAMP_CORE_BE.get(), pos, state);
    }

    public String type() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CampCoreBlockEntity be) {
        if (++be.timer >= CHECK_TICKS && level instanceof ServerLevel server) {
            be.timer = 0;
            CampManager.check(server, pos, be);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Tipo", type);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Tipo")) {
            type = tag.getString("Tipo");
        }
    }
}
