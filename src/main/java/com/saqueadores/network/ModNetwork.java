package com.saqueadores.network;

import com.saqueadores.SaqueadoresMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Canal de red del mod (servidor → cliente). */
public final class ModNetwork {
    private static final String VERSION = "1";
    public static final ResourceLocation CHANNEL_ID = new ResourceLocation(SaqueadoresMod.MOD_ID, "main");
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(CHANNEL_ID,
            () -> VERSION, VERSION::equals, VERSION::equals);

    private ModNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(IndicatorPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(IndicatorPacket::encode)
                .decoder(IndicatorPacket::decode)
                .consumerMainThread(IndicatorPacket::handle)
                .add();
        CHANNEL.messageBuilder(LowHealthPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(LowHealthPacket::encode)
                .decoder(LowHealthPacket::decode)
                .consumerMainThread(LowHealthPacket::handle)
                .add();
    }

    public static void send(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
