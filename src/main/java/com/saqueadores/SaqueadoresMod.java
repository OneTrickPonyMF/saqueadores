package com.saqueadores;

import com.mojang.logging.LogUtils;
import com.saqueadores.awareness.NoiseEvents;
import com.saqueadores.combat.CombatEvents;
import com.saqueadores.network.ModNetwork;
import com.saqueadores.registry.ModBlocks;
import com.saqueadores.registry.ModLoot;
import com.saqueadores.patrol.PatrolSpawner;
import com.saqueadores.player.PlayerSounds;
import com.saqueadores.command.SaqueadorCommand;
import com.saqueadores.registry.ModEntities;
import com.saqueadores.registry.ModItems;
import com.saqueadores.registry.ModSounds;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(SaqueadoresMod.MOD_ID)
public class SaqueadoresMod {
    public static final String MOD_ID = "saqueadores";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SaqueadoresMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITIES.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.BLOCK_ENTITIES.register(modBus);
        ModLoot.LOOT_FUNCTIONS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        modBus.addListener(ModEntities::onAttributes);
        modBus.addListener(ModItems::onCreativeTab);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SaqueadoresConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SaqueadoresConfig.CLIENT_SPEC);
        ModNetwork.register();

        MinecraftForge.EVENT_BUS.addListener(SaqueadorCommand::onRegisterCommands);
        MinecraftForge.EVENT_BUS.register(NoiseEvents.class);
        MinecraftForge.EVENT_BUS.register(CombatEvents.class);
        MinecraftForge.EVENT_BUS.register(PatrolSpawner.class);
        MinecraftForge.EVENT_BUS.register(PlayerSounds.class);
        LOGGER.info("Saqueadores cargado");
    }
}
