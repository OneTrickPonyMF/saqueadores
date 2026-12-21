package com.saqueadores.registry;

import com.saqueadores.SaqueadoresMod;
import com.saqueadores.entity.SaqueadorEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SaqueadoresMod.MOD_ID);

    public static final RegistryObject<EntityType<SaqueadorEntity>> SAQUEADOR = ENTITIES.register("saqueador",
            () -> EntityType.Builder.<SaqueadorEntity>of(SaqueadorEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build("saqueador"));

    private ModEntities() {}

    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(SAQUEADOR.get(), SaqueadorEntity.createAttributes().build());
    }
}
