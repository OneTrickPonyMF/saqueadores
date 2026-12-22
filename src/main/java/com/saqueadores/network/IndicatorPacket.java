package com.saqueadores.network;

import com.saqueadores.awareness.Indicator;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Le dice a un jugador qué indicador ver sobre un saqueador. */
public record IndicatorPacket(int entityId, Indicator indicator) {

    public static void encode(IndicatorPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeByte(msg.indicator.kind().ordinal());
        buf.writeByte(Math.round(msg.indicator.fill() * 255));
    }

    public static IndicatorPacket decode(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        Indicator.Kind[] kinds = Indicator.Kind.values();
        int k = buf.readUnsignedByte();
        Indicator.Kind kind = kinds[Math.min(k, kinds.length - 1)];
        float fill = buf.readUnsignedByte() / 255f;
        return new IndicatorPacket(id, new Indicator(kind, fill));
    }

    public static void handle(IndicatorPacket msg, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.saqueadores.client.ClientIndicators.apply(msg));
    }
}
