package com.saqueadores;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(SaqueadoresMod.MOD_ID)
public class SaqueadoresMod {
    public static final String MOD_ID = "saqueadores";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SaqueadoresMod(FMLJavaModLoadingContext ctx) {
        LOGGER.info("Saqueadores cargado");
    }
}
