package com.saqueadores.camp;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

/** Pregunta a FTB Chunks (si está) si un lugar está reclamado. Por reflexión: no hace falta FTB Chunks para compilar. */
final class FtbChunksCompat {
    private static final Logger LOG = LogUtils.getLogger();
    private static boolean failed;
    private static Method api;
    private static Method isManagerLoaded;
    private static Method getManager;
    private static Method getChunk;
    private static Constructor<?> chunkDimPos;

    private FtbChunksCompat() {}

    static boolean isClaimed(ServerLevel level, BlockPos pos) {
        if (failed || !ModList.get().isLoaded("ftbchunks")) {
            return false;
        }
        try {
            if (api == null) {
                Class<?> apiClass = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI");
                Class<?> apiIface = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI$API");
                Class<?> manager = Class.forName("dev.ftb.mods.ftbchunks.api.ClaimedChunkManager");
                Class<?> cdp = Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
                isManagerLoaded = apiIface.getMethod("isManagerLoaded");
                getManager = apiIface.getMethod("getManager");
                getChunk = manager.getMethod("getChunk", cdp);
                chunkDimPos = cdp.getConstructor(Level.class, BlockPos.class);
                api = apiClass.getMethod("api");
            }
            Object a = api.invoke(null);
            if (!(Boolean) isManagerLoaded.invoke(a)) {
                return false;
            }
            Object manager = getManager.invoke(a);
            return getChunk.invoke(manager, chunkDimPos.newInstance(level, pos)) != null;
        } catch (Throwable t) {
            failed = true;
            LOG.warn("No se pudo consultar FTB Chunks; los campamentos no van a respetar las zonas reclamadas", t);
            return false;
        }
    }
}
