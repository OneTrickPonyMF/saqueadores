package com.saqueadores.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * Un jugador tiene (o ya no tiene) poca vida: los clientes cercanos hacen sonar su quejido, pegado a él, uno detrás
 * del otro con una pausa entre medio. Se repite cada 2 s mientras dura, por si alguien llega cerca después.
 * {@code cut}: sonó el alivio de curado, se corta el audio que esté sonando.
 */
public record LowHealthPacket(int entityId, boolean low, boolean cut, int pauseMinTicks, int pauseMaxTicks) {

    public static void encode(LowHealthPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeBoolean(msg.low);
        buf.writeBoolean(msg.cut);
        buf.writeVarInt(msg.pauseMinTicks);
        buf.writeVarInt(msg.pauseMaxTicks);
    }

    public static LowHealthPacket decode(FriendlyByteBuf buf) {
        return new LowHealthPacket(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(),
                buf.readVarInt());
    }

    public static void handle(LowHealthPacket msg, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.saqueadores.client.ClientBreathing.apply(msg));
    }
}
