package com.saqueadores.api;

import com.saqueadores.camp.CampData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Consulta de campamentos para otros mods. */
public final class Camps {
    private Camps() {}

    /** Núcleos de los campamentos del overworld que tienen gente. */
    public static List<BlockPos> populated(ServerLevel any) {
        List<BlockPos> out = new ArrayList<>();
        String dim = Level.OVERWORLD.location().toString();
        for (Map.Entry<String, com.saqueadores.camp.CampRegistry.Camp> e : CampData.get(any).registry().all().entrySet()) {
            if (e.getValue().alive > 0 && CampData.dimensionOf(e.getKey()).equals(dim)) {
                out.add(CampData.posOf(e.getKey()));
            }
        }
        return out;
    }
}
