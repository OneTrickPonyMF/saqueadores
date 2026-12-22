package com.saqueadores.client;

import com.saqueadores.entity.SaqueadorEntity;
import com.saqueadores.network.IndicatorPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

/** Recibe los indicadores del servidor y los guarda en el saqueador del cliente. */
public final class ClientIndicators {
    private ClientIndicators() {}

    public static void apply(IndicatorPacket msg) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(msg.entityId()) instanceof SaqueadorEntity e) {
            e.setClientIndicator(msg.indicator());
        }
    }
}
